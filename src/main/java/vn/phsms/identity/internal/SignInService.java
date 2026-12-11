package vn.phsms.identity.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.phsms.audit.AuditWriter;
import vn.phsms.audit.AuditWriter.AuditEntry;
import vn.phsms.identity.internal.session.ClientDetails;
import vn.phsms.identity.internal.session.SessionGrant;
import vn.phsms.identity.internal.session.Sessions;
import vn.phsms.messaging.MessageChannelPort;
import vn.phsms.messaging.OutboundMessage;

/** FR-AUTH-003 sign in with credentials and progressive lockout (SDS 06 §2.1, §2.3, THR-12). */
@Service
class SignInService {

    private static final String USER_ACCOUNT = "USER_ACCOUNT";

    private final JdbcClient jdbc;
    private final Clock clock;
    private final PasswordEncoder passwords;
    private final Sessions sessions;
    private final SecretHasher hasher;
    private final UnknownIdentifierLockouts unknownLockouts;
    private final AuditWriter audit;
    private final MessageChannelPort messages;
    /** Verified against when the identifier is unknown, so both failures cost one Argon2id run (FR-AUTH-003 AC3). */
    private final String dummyHash;

    SignInService(JdbcClient jdbc, Clock clock, PasswordEncoder passwords, Sessions sessions, SecretHasher hasher,
                  UnknownIdentifierLockouts unknownLockouts, AuditWriter audit, MessageChannelPort messages) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.passwords = passwords;
        this.sessions = sessions;
        this.hasher = hasher;
        this.unknownLockouts = unknownLockouts;
        this.audit = audit;
        this.messages = messages;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    /** One sign-in attempt (SDS 05 §2 command object). */
    record LoginAttempt(String identifier, String password, String ip, String userAgent) {
    }

    sealed interface Result {
        record SignedIn(SessionGrant grant) implements Result {
        }

        record InvalidCredentials() implements Result {
        }

        record Locked(Duration retryAfter) implements Result {
        }
    }

    private record Account(UUID id, String passwordHash, int failures, Instant lockedUntil) {
        Duration lockRemaining(Instant now) {
            return lockedUntil != null && lockedUntil.isAfter(now) ? Duration.between(now, lockedUntil) : null;
        }
    }

    /**
     * Checks the password of an ACTIVE account found by a verified phone or email. Unknown identifiers fail and
     * lock the same way. Attempts during a lock are not counted, so they cannot extend it. Failures return
     * normally so the counter and their audit events commit.
     */
    @Transactional
    Result login(LoginAttempt attempt) {
        Instant now = clock.instant();
        String ipHash = hasher.ipHash(attempt.ip());
        Optional<Account> found = findActive(attempt.identifier());
        Duration locked = found.isPresent() ? found.get().lockRemaining(now) : unknownLockouts.lockRemaining(attempt.identifier());
        UUID userId = found.map(Account::id).orElse(null);
        if (locked != null) {
            audit.record(AuditEntry.failure(userId, "LOGIN_FAILED", USER_ACCOUNT, userId, "ACCOUNT_LOCKED", ipHash));
            return new Result.Locked(locked);
        }
        boolean matches = passwords.matches(attempt.password(), found.map(Account::passwordHash).orElse(dummyHash));
        if (found.isEmpty() || !matches) {
            audit.record(AuditEntry.failure(userId, "LOGIN_FAILED", USER_ACCOUNT, userId, "INVALID_CREDENTIALS", ipHash));
            found.ifPresentOrElse(account -> recordFailure(account, now, ipHash),
                    () -> unknownLockouts.recordFailure(attempt.identifier()));
            return new Result.InvalidCredentials();
        }
        Account account = found.get();
        jdbc.sql("""
                update iam.user_account set failed_login_count = 0, locked_until = null, updated_at = ?,
                                            version = version + 1
                where id = ?
                """).params(ts(now), account.id()).update();
        if (passwords.upgradeEncoding(account.passwordHash())) {
            // Argon2id parameters changed since this hash was made (SDS 06 §2.1).
            jdbc.sql("update iam.credential set password_hash = ? where user_id = ?")
                    .params(passwords.encode(attempt.password()), account.id()).update();
        }
        SessionGrant grant = sessions.start(account.id(), new ClientDetails(ipHash, attempt.userAgent()));
        audit.record(AuditEntry.success(account.id(), "LOGIN_SUCCESS", USER_ACCOUNT, account.id(), ipHash));
        return new Result.SignedIn(grant);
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

    private void recordFailure(Account account, Instant now, String ipHash) {
        int failures = account.failures() + 1;
        Duration lock = Lockout.after(failures);
        jdbc.sql("""
                update iam.user_account set failed_login_count = ?, locked_until = ?, updated_at = ?, version = version + 1
                where id = ?
                """).params(failures, lock == null ? null : ts(now.plus(lock)), ts(now), account.id()).update();
        if (lock != null) {
            audit.record(AuditEntry.success(account.id(), "ACCOUNT_LOCKED", USER_ACCOUNT, account.id(), ipHash));
            if (failures == Lockout.LOCK_AFTER_FAILURES) {
                // One notice per lock streak: relocks must not let anyone send SMS to the owner at will (THR-12).
                notifyLocked(account.id(), lock);
            }
        }
    }

    /** FR-AUTH-003 AC2: the owner learns of the lock on the verified phone, after commit. */
    private void notifyLocked(UUID userId, Duration lock) {
        jdbc.sql("""
                select value from iam.user_contact
                where user_id = ? and type = 'PHONE' and verified_at is not null and active
                order by "primary" desc limit 1
                """).param(userId).query(String.class).optional().ifPresent(phone -> {
            var message = new OutboundMessage(OutboundMessage.Channel.SMS, phone, "ACCOUNT_LOCKED",
                    Map.of("minutes", String.valueOf(lock.toMinutes())));
            AfterCommit.run("send lock notice to user " + userId, () -> messages.send(message));
        });
    }

    private static Instant toInstant(OffsetDateTime value) {
        return value == null ? null : value.toInstant();
    }

    private static OffsetDateTime ts(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
