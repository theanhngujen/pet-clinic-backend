package vn.phsms.identity.internal;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import vn.phsms.messaging.MessageChannelPort;
import vn.phsms.messaging.OutboundMessage;
import vn.phsms.shared.Ids;
import vn.phsms.shared.RateLimitedException;

/**
 * Contact-verification codes (FR-AUTH-002, NFR-SEC-06): 6 digits, stored as a keyed hash, valid 5 min,
 * at most 5 attempts, send limits per destination and IP (SDS 06 §9). Callers run inside a transaction.
 */
@Component
class OtpChallenges {

    static final Duration TTL = Duration.ofMinutes(5);
    static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    /** Cooldown after the attempt limit before a new code is sent (FR-AUTH-002 AC2; PROPOSED value). */
    static final Duration LOCKOUT_COOLDOWN = Duration.ofMinutes(15);
    static final int MAX_ATTEMPTS = 5;

    private static final String OTP_PURPOSE = "otp";
    private static final String DESTINATION_PURPOSE = "destination";
    private static final String IP_PURPOSE = "ip";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Logger log = LoggerFactory.getLogger(OtpChallenges.class);

    private final JdbcClient jdbc;
    private final Clock clock;
    private final SecretHasher hasher;
    private final MessageChannelPort messages;
    private final OtpLimits limits;

    OtpChallenges(JdbcClient jdbc, Clock clock, SecretHasher hasher, MessageChannelPort messages, OtpLimits limits) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.hasher = hasher;
        this.messages = messages;
        this.limits = limits;
    }

    /** Where a code goes and who asked, in the hashed form the limits and audit use. */
    record Destination(String phone, String hash, String ipHash) {
    }

    record Issued(UUID id, Instant expiresAt, Instant resendAvailableAt) {
    }

    enum Result { MATCHED, INVALID, EXPIRED, ATTEMPTS_EXCEEDED }

    record Check(Result result, UUID userId, UUID contactId) {
    }

    Destination destination(String phone, String ip) {
        return new Destination(phone, hasher.hash(DESTINATION_PURPOSE, phone), ip == null ? null : hasher.hash(IP_PURPOSE, ip));
    }

    /**
     * Takes the per-destination lock (held to commit) and refuses with 429 when a limit applies:
     * resend cooldown, lockout after too many attempts, hourly cap per destination and per IP.
     */
    void lockAndCheckSendLimits(Destination d, Instant now) {
        lockDestination(d.hash());
        Instant hourAgo = now.minus(Duration.ofHours(1));
        record Sent(Instant at, int attempts) {
        }
        var recent = jdbc.sql("""
                select created_at, attempts from iam.otp_challenge
                where destination_hash = ? and created_at > ? order by created_at desc
                """).params(d.hash(), ts(hourAgo))
                .query((rs, n) -> new Sent(rs.getObject(1, OffsetDateTime.class).toInstant(), rs.getInt(2))).list();
        for (Sent s : recent) {
            Instant until = s.attempts() >= MAX_ATTEMPTS ? s.at().plus(LOCKOUT_COOLDOWN) : null;
            if (until != null && until.isAfter(now)) {
                throw new RateLimitedException(Duration.between(now, until));
            }
        }
        if (!recent.isEmpty() && recent.getFirst().at().plus(RESEND_COOLDOWN).isAfter(now)) {
            throw new RateLimitedException(Duration.between(now, recent.getFirst().at().plus(RESEND_COOLDOWN)));
        }
        if (recent.size() >= limits.perDestinationPerHour()) {
            throw new RateLimitedException(Duration.between(now, recent.getLast().at().plus(Duration.ofHours(1))));
        }
        if (d.ipHash() != null) {
            long ipCount = jdbc.sql("select count(*) from iam.otp_challenge where ip_hash = ? and created_at > ?")
                    .params(d.ipHash(), ts(hourAgo)).query(Long.class).single();
            if (ipCount >= limits.perIpPerHour()) {
                throw new RateLimitedException(Duration.ofMinutes(1));
            }
        }
    }

    /** Issues a new code for the contact; earlier open codes for it stop working. Sent after commit. */
    Issued issue(UUID userId, UUID contactId, Destination d, Instant now) {
        // consumed_at closes the earlier challenges: only the newest code can verify the contact.
        jdbc.sql("""
                update iam.otp_challenge set consumed_at = ?
                where contact_id = ? and purpose = 'VERIFY_CONTACT' and consumed_at is null
                """).params(ts(now), contactId).update();
        UUID id = Ids.newId(clock);
        String code = "%06d".formatted(RANDOM.nextInt(1_000_000));
        Instant expiresAt = now.plus(TTL);
        jdbc.sql("""
                insert into iam.otp_challenge (id, purpose, channel, user_id, contact_id, destination_hash, code_hash,
                                               expires_at, ip_hash, created_at)
                values (?, 'VERIFY_CONTACT', 'SMS', ?, ?, ?, ?, ?, ?, ?)
                """).params(id, userId, contactId, d.hash(), hasher.hash(OTP_PURPOSE, id + ":" + code), ts(expiresAt),
                        d.ipHash(), ts(now)).update();
        var message = new OutboundMessage(OutboundMessage.Channel.SMS, d.phone(), "VERIFY_CONTACT", Map.of("code", code));
        afterCommit(() -> {
            try {
                messages.send(message);
            } catch (RuntimeException e) {
                // The account exists; the user can ask for a new code after the cooldown.
                log.error("Verification code could not be sent for challenge {}", id, e);
            }
        });
        return new Issued(id, expiresAt, now.plus(RESEND_COOLDOWN));
    }

    /**
     * Counts one attempt and compares the code. Takes the destination lock first, so two accounts
     * cannot verify the same phone at the same time (BR-DAT-012).
     */
    Check check(UUID challengeId, String code, Instant now) {
        var destination = jdbc.sql("select destination_hash from iam.otp_challenge where id = ? and purpose = 'VERIFY_CONTACT'")
                .param(challengeId).query(String.class).optional();
        if (destination.isEmpty()) {
            return new Check(Result.INVALID, null, null);
        }
        lockDestination(destination.get());
        record Row(UUID userId, UUID contactId, String codeHash, Instant expiresAt, int attempts, boolean consumed) {
        }
        Row row = jdbc.sql("""
                select user_id, contact_id, code_hash, expires_at, attempts, consumed_at
                from iam.otp_challenge where id = ? for update
                """).param(challengeId).query((rs, n) -> new Row(
                        rs.getObject("user_id", UUID.class), rs.getObject("contact_id", UUID.class),
                        rs.getString("code_hash"), rs.getObject("expires_at", OffsetDateTime.class).toInstant(),
                        rs.getInt("attempts"), rs.getObject("consumed_at") != null))
                .single();
        if (row.consumed()) {
            return new Check(Result.INVALID, row.userId(), row.contactId());
        }
        if (row.attempts() >= MAX_ATTEMPTS) {
            return new Check(Result.ATTEMPTS_EXCEEDED, row.userId(), row.contactId());
        }
        if (now.isAfter(row.expiresAt())) {
            return new Check(Result.EXPIRED, row.userId(), row.contactId());
        }
        jdbc.sql("update iam.otp_challenge set attempts = attempts + 1 where id = ?").param(challengeId).update();
        if (!hasher.matches(OTP_PURPOSE, challengeId + ":" + code, row.codeHash())) {
            return new Check(Result.INVALID, row.userId(), row.contactId());
        }
        jdbc.sql("update iam.otp_challenge set consumed_at = ? where id = ?").params(ts(now), challengeId).update();
        return new Check(Result.MATCHED, row.userId(), row.contactId());
    }

    String ipHash(String ip) {
        return ip == null ? null : hasher.hash(IP_PURPOSE, ip);
    }

    private void lockDestination(String destinationHash) {
        jdbc.sql("select pg_advisory_xact_lock(hashtextextended(?, 0))").param(destinationHash).query().singleRow();
    }

    private static void afterCommit(Runnable action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }

    private static OffsetDateTime ts(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
