package vn.phsms.identity.internal.user;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import vn.phsms.shared.ConflictException;
import vn.phsms.shared.Ids;

/**
 * The User module (glossary: User; SDS 06 §2.1): owns {@code iam.user_account}, {@code iam.credential} and
 * {@code iam.user_contact}, the account status, the password and the lockout. Every operation joins the caller's
 * transaction, so the caller's OTP, consent and audit writes commit or roll back with it. Callers keep the audit
 * events and messages; the results say what happened.
 */
@Component
public class Users {

    private final JdbcClient jdbc;
    private final Clock clock;
    private final PasswordEncoder passwords;
    private final UnknownIdentifierLockouts unknownLockouts;
    /** Verified against when the identifier is unknown, so both failures cost one Argon2id run (FR-AUTH-003 AC3). */
    private final String dummyHash;

    Users(JdbcClient jdbc, Clock clock, PasswordEncoder passwords, UnknownIdentifierLockouts unknownLockouts) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.passwords = passwords;
        this.unknownLockouts = unknownLockouts;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    /**
     * FR-AUTH-001: creates the user in {@code PENDING_VERIFICATION} with its phone and optional email. A phone that
     * is still pending is taken over (one pending user per phone): profile and password are replaced and earlier
     * unverified emails dropped. Call it while holding the OTP destination lock for the phone, which serialises two
     * registrations of the same number.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Registration register(NewUser user) {
        Instant now = clock.instant();
        if (phoneVerifiedByOpenUser(user.phone())) {
            return new Registration.PhoneTaken();
        }
        record Pending(UUID userId, UUID phoneContactId) {
        }
        Optional<Pending> pending = jdbc.sql("""
                select u.id, c.id from iam.user_account u join iam.user_contact c on c.user_id = u.id
                where u.status = 'PENDING_VERIFICATION' and c.type = 'PHONE' and c.value = ? and c.active
                  and c.verified_at is null
                order by u.created_at desc limit 1
                """).param(user.phone()).query((rs, n) -> new Pending(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class)))
                .optional();
        UUID userId;
        UUID phoneId;
        if (pending.isPresent()) {
            userId = pending.get().userId();
            phoneId = pending.get().phoneContactId();
            jdbc.sql("""
                    update iam.user_account set display_name = ?, locale = ?, privacy_notice_version = ?, updated_at = ?,
                                                version = version + 1
                    where id = ?
                    """).params(user.displayName(), user.locale(), user.privacyNoticeVersion(), ts(now), userId).update();
            jdbc.sql("update iam.credential set password_hash = ?, changed_at = ? where user_id = ?")
                    .params(passwords.encode(user.password()), ts(now), userId).update();
            jdbc.sql("update iam.user_contact set active = false where user_id = ? and type = 'EMAIL' and verified_at is null")
                    .param(userId).update();
        } else {
            userId = Ids.newId(clock);
            jdbc.sql("""
                    insert into iam.user_account (id, status, display_name, locale, privacy_notice_version, created_at,
                                                  updated_at)
                    values (?, 'PENDING_VERIFICATION', ?, ?, ?, ?, ?)
                    """).params(userId, user.displayName(), user.locale(), user.privacyNoticeVersion(), ts(now), ts(now))
                    .update();
            jdbc.sql("insert into iam.credential (user_id, password_hash, changed_at) values (?, ?, ?)")
                    .params(userId, passwords.encode(user.password()), ts(now)).update();
            phoneId = insertContact(userId, "PHONE", user.phone(), true, now);
        }
        if (user.email() != null) {
            insertContact(userId, "EMAIL", user.email(), false, now);
        }
        return new Registration.Registered(userId, phoneId);
    }

    /**
     * FR-AUTH-002: marks the contact verified and activates its user if pending. When another user verifies the
     * same contact concurrently, the unique index decides and this throws {@code ConflictException("DUPLICATE")}:
     * PostgreSQL has aborted the transaction, so the caller cannot carry on.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public ContactVerification verifyContact(UUID contactId) {
        if (verifiedElsewhere(contactId)) {
            return ContactVerification.HELD_ELSEWHERE;
        }
        Instant now = clock.instant();
        try {
            jdbc.sql("update iam.user_contact set verified_at = ? where id = ?").params(ts(now), contactId).update();
        } catch (DuplicateKeyException e) {
            throw new ConflictException("DUPLICATE");
        }
        jdbc.sql("""
                update iam.user_account set status = 'ACTIVE', updated_at = ?, version = version + 1
                where id = (select user_id from iam.user_contact where id = ?) and status = 'PENDING_VERIFICATION'
                """).params(ts(now), contactId).update();
        return ContactVerification.VERIFIED;
    }

    /**
     * FR-AUTH-003: checks the password of the active user with this verified phone or email, with progressive
     * lockout. Unknown identifiers cost the same and lock the same. Attempts during a lock are neither checked nor
     * counted, so they cannot extend it. Success clears the failure count and rehashes an outdated password hash.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Authentication authenticate(String identifier, String password) {
        Instant now = clock.instant();
        Optional<Account> found = findActive(identifier);
        UUID userId = found.map(Account::id).orElse(null);
        Duration locked = found.isPresent() ? found.get().lockRemaining(now) : unknownLockouts.lockRemaining(identifier);
        if (locked != null) {
            return new Authentication.Refused(userId, Refusal.LOCKED, locked, null);
        }
        boolean matches = passwords.matches(password, found.map(Account::passwordHash).orElse(dummyHash));
        if (found.isEmpty()) {
            unknownLockouts.recordFailure(identifier);
            return new Authentication.Refused(null, Refusal.INVALID_CREDENTIALS, null, null);
        }
        Account account = found.get();
        if (!matches) {
            return new Authentication.Refused(userId, Refusal.INVALID_CREDENTIALS, null, recordFailure(account, now));
        }
        jdbc.sql("""
                update iam.user_account set failed_login_count = 0, locked_until = null, updated_at = ?,
                                            version = version + 1
                where id = ?
                """).params(ts(now), userId).update();
        if (passwords.upgradeEncoding(account.passwordHash())) {
            // Argon2id parameters changed since this hash was made (SDS 06 §2.1).
            jdbc.sql("update iam.credential set password_hash = ? where user_id = ?")
                    .params(passwords.encode(password), userId).update();
        }
        return new Authentication.Authenticated(userId);
    }

    private record Account(UUID id, String passwordHash, int failures, Instant lockedUntil) {
        Duration lockRemaining(Instant now) {
            return lockedUntil != null && lockedUntil.isAfter(now) ? Duration.between(now, lockedUntil) : null;
        }
    }

    private Optional<Account> findActive(String identifier) {
        // user_contact.value is citext: emails match regardless of case.
        return jdbc.sql("""
                select u.id, cr.password_hash, u.failed_login_count, u.locked_until from iam.user_contact c
                join iam.user_account u on u.id = c.user_id
                join iam.credential cr on cr.user_id = u.id
                where c.value = ? and c.verified_at is not null and c.active and u.status = 'ACTIVE'
                for update of u
                """).param(identifier).query((rs, n) -> new Account(rs.getObject(1, UUID.class), rs.getString(2),
                        rs.getInt(3), toInstant(rs.getObject(4, OffsetDateTime.class))))
                .optional();
    }

    private NewLock recordFailure(Account account, Instant now) {
        int failures = account.failures() + 1;
        Duration lock = Lockout.after(failures);
        jdbc.sql("""
                update iam.user_account set failed_login_count = ?, locked_until = ?, updated_at = ?, version = version + 1
                where id = ?
                """).params(failures, lock == null ? null : ts(now.plus(lock)), ts(now), account.id()).update();
        if (lock == null) {
            return null;
        }
        return new NewLock(lock, failures == Lockout.LOCK_AFTER_FAILURES ? verifiedPhone(account.id()) : null);
    }

    private String verifiedPhone(UUID userId) {
        return jdbc.sql("""
                select value from iam.user_contact
                where user_id = ? and type = 'PHONE' and verified_at is not null and active
                order by "primary" desc limit 1
                """).param(userId).query(String.class).optional().orElse(null);
    }

    private boolean phoneVerifiedByOpenUser(String phone) {
        return jdbc.sql("""
                select exists (select 1 from iam.user_contact c join iam.user_account u on u.id = c.user_id
                               where c.type = 'PHONE' and c.value = ? and c.verified_at is not null and c.active
                                 and u.status <> 'CLOSED')
                """).param(phone).query(Boolean.class).single();
    }

    /** BR-DAT-012: another active identity already holds this contact as verified; no automatic merge. */
    private boolean verifiedElsewhere(UUID contactId) {
        return jdbc.sql("""
                select exists (select 1 from iam.user_contact mine
                               join iam.user_contact other on other.type = mine.type and other.value = mine.value
                               where mine.id = ? and other.id <> mine.id and other.verified_at is not null and other.active)
                """).param(contactId).query(Boolean.class).single();
    }

    private UUID insertContact(UUID userId, String type, String value, boolean primary, Instant now) {
        UUID id = Ids.newId(clock);
        jdbc.sql("""
                insert into iam.user_contact (id, user_id, type, value, "primary", created_at)
                values (?, ?, ?, ?, ?, ?)
                """).params(id, userId, type, value, primary, ts(now)).update();
        return id;
    }

    private static Instant toInstant(OffsetDateTime value) {
        return value == null ? null : value.toInstant();
    }

    private static OffsetDateTime ts(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
