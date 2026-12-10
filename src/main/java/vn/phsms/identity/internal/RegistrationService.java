package vn.phsms.identity.internal;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.phsms.audit.AuditWriter;
import vn.phsms.audit.AuditWriter.AuditEntry;
import vn.phsms.shared.ConflictException;
import vn.phsms.shared.Ids;

/** FR-AUTH-001 register and FR-AUTH-002 contact verification (SDS 06 §2.1). */
@Service
class RegistrationService {

    private static final String USER_ACCOUNT = "USER_ACCOUNT";

    private final JdbcClient jdbc;
    private final Clock clock;
    private final PasswordEncoder passwords;
    private final OtpChallenges otp;
    private final AuditWriter audit;

    RegistrationService(JdbcClient jdbc, Clock clock, PasswordEncoder passwords, OtpChallenges otp, AuditWriter audit) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.passwords = passwords;
        this.otp = otp;
        this.audit = audit;
    }

    record Registration(String displayName, String phone, String email, String password,
                        String privacyNoticeVersion, String locale, String ip) {
    }

    /**
     * Creates the account in {@code PENDING_VERIFICATION} and sends a code to the phone. A phone that is still
     * pending is taken over by the new registration (one pending account per phone; earlier codes stop working).
     */
    @Transactional
    OtpChallenges.Issued register(Registration r) {
        Instant now = clock.instant();
        var destination = otp.destination(r.phone(), r.ip());
        otp.lockAndCheckSendLimits(destination, now);
        if (phoneVerifiedByActiveAccount(r.phone())) {
            // Same answer for owner and staff accounts: the body only points to sign-in or recovery (FR-AUTH-001 AC2).
            throw new ConflictException("DUPLICATE");
        }
        record Pending(UUID userId, UUID phoneContactId) {
        }
        Optional<Pending> pending = jdbc.sql("""
                select u.id, c.id from iam.user_account u join iam.user_contact c on c.user_id = u.id
                where u.status = 'PENDING_VERIFICATION' and c.type = 'PHONE' and c.value = ? and c.active
                  and c.verified_at is null
                order by u.created_at desc limit 1
                """).param(r.phone()).query((rs, n) -> new Pending(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class)))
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
                    """).params(r.displayName(), r.locale(), r.privacyNoticeVersion(), ts(now), userId).update();
            jdbc.sql("update iam.credential set password_hash = ?, changed_at = ? where user_id = ?")
                    .params(passwords.encode(r.password()), ts(now), userId).update();
            jdbc.sql("update iam.user_contact set active = false where user_id = ? and type = 'EMAIL' and verified_at is null")
                    .param(userId).update();
        } else {
            userId = Ids.newId(clock);
            jdbc.sql("""
                    insert into iam.user_account (id, status, display_name, locale, privacy_notice_version, created_at,
                                                  updated_at)
                    values (?, 'PENDING_VERIFICATION', ?, ?, ?, ?, ?)
                    """).params(userId, r.displayName(), r.locale(), r.privacyNoticeVersion(), ts(now), ts(now)).update();
            jdbc.sql("insert into iam.credential (user_id, password_hash, changed_at) values (?, ?, ?)")
                    .params(userId, passwords.encode(r.password()), ts(now)).update();
            phoneId = insertContact(userId, "PHONE", r.phone(), true, now);
        }
        if (r.email() != null) {
            insertContact(userId, "EMAIL", r.email(), false, now);
        }
        // FR-AUTH-001 AC3: the accepted privacy-notice version, as an insert-only consent record.
        jdbc.sql("""
                insert into iam.consent_record (id, user_id, type, document_version, granted_at)
                values (?, ?, 'PRIVACY_NOTICE', ?, ?)
                """).params(Ids.newId(clock), userId, r.privacyNoticeVersion(), ts(now)).update();
        audit.record(AuditEntry.success(userId, "USER_REGISTERED", USER_ACCOUNT, userId, destination.ipHash()));
        return otp.issue(userId, phoneId, destination, now);
    }

    enum Outcome { VERIFIED, INVALID, EXPIRED, ATTEMPTS_EXCEEDED, DUPLICATE }

    /**
     * FR-AUTH-002: checks the code and, when it matches, verifies the contact and activates the account.
     * Failures return normally so the counted attempt and its audit event commit.
     */
    @Transactional
    Outcome confirm(UUID challengeId, String code, String ip) {
        Instant now = clock.instant();
        String ipHash = otp.ipHash(ip);
        var check = otp.check(challengeId, code, now);
        Outcome outcome = switch (check.result()) {
            case INVALID -> Outcome.INVALID;
            case EXPIRED -> Outcome.EXPIRED;
            case ATTEMPTS_EXCEEDED -> Outcome.ATTEMPTS_EXCEEDED;
            case MATCHED -> verifiedElsewhere(check.contactId()) ? Outcome.DUPLICATE : Outcome.VERIFIED;
        };
        if (outcome != Outcome.VERIFIED) {
            if (check.userId() != null) {
                audit.record(AuditEntry.failure(check.userId(), "CONTACT_VERIFICATION_FAILED", USER_ACCOUNT,
                        check.userId(), outcome.name(), ipHash));
            }
            return outcome;
        }
        jdbc.sql("update iam.user_contact set verified_at = ? where id = ?").params(ts(now), check.contactId()).update();
        jdbc.sql("""
                update iam.user_account set status = 'ACTIVE', updated_at = ?, version = version + 1
                where id = ? and status = 'PENDING_VERIFICATION'
                """).params(ts(now), check.userId()).update();
        audit.record(AuditEntry.success(check.userId(), "CONTACT_VERIFIED", USER_ACCOUNT, check.userId(), ipHash));
        return Outcome.VERIFIED;
    }

    private boolean phoneVerifiedByActiveAccount(String phone) {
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

    private static OffsetDateTime ts(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
