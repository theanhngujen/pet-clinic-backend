package vn.phsms.identity.internal.otp;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import vn.phsms.identity.internal.AfterCommit;
import vn.phsms.identity.internal.SecretHasher;
import vn.phsms.messaging.MessageChannelPort;
import vn.phsms.messaging.OutboundMessage;
import vn.phsms.shared.Ids;
import vn.phsms.shared.RateLimitedException;

/**
 * One-time codes sent to a contact (FR-AUTH-002, FR-AUTH-005, NFR-SEC-06): 6 digits, stored as a keyed hash, valid
 * 5 min, at most 5 attempts, send limits per destination and IP (SDS 06 §9). A code checks only for the purpose it
 * was issued for. Callers run inside a transaction.
 */
@Component
public class OtpChallenges {

    public static final Duration TTL = Duration.ofMinutes(5);
    public static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    /** Cooldown after the attempt limit before a new code is sent (FR-AUTH-002 AC2; PROPOSED value). */
    public static final Duration LOCKOUT_COOLDOWN = Duration.ofMinutes(15);
    static final int MAX_ATTEMPTS = 5;

    private static final String OTP_PURPOSE = "otp";
    private static final String DESTINATION_PURPOSE = "destination";
    private static final SecureRandom RANDOM = new SecureRandom();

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

    /** What a code is for; the database allows the same values (SDS 03 §5.1). */
    public enum Purpose { VERIFY_CONTACT, PASSWORD_RESET }

    /** Where a code goes and who asked, in the hashed form the limits and audit use. */
    public record Destination(OutboundMessage.Channel channel, String address, String hash, String ipHash) {
    }

    public record Issued(UUID id, OutboundMessage.Channel channel, Instant expiresAt, Instant resendAvailableAt) {
    }

    public enum Result { MATCHED, INVALID, EXPIRED, ATTEMPTS_EXCEEDED }

    /** {@code userId} and {@code contactId} are null for an unknown challenge and for a decoy. */
    public record Check(Result result, UUID userId, UUID contactId) {
    }

    /**
     * An SMS to a phone, or an email to an address containing {@code @}. Emails are compared in lower case, so
     * changing the case of an address does not escape the per-destination limits.
     */
    public Destination destination(String address, String ip) {
        boolean email = address.indexOf('@') >= 0;
        String key = email ? address.toLowerCase(Locale.ROOT) : address;
        return new Destination(email ? OutboundMessage.Channel.EMAIL : OutboundMessage.Channel.SMS, address,
                hasher.hash(DESTINATION_PURPOSE, key), hasher.ipHash(ip));
    }

    /**
     * Takes the per-destination lock (held to commit) and refuses with 429 when a limit applies:
     * resend cooldown, lockout after too many attempts, hourly cap per destination and per IP.
     */
    public void lockAndCheckSendLimits(Destination d, Instant now) {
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

    /**
     * Issues a new code for the contact, sent after commit with the purpose as message template. Earlier open codes
     * of the same purpose for the contact stop working.
     */
    public Issued issue(Purpose purpose, UUID userId, UUID contactId, Destination d, Instant now) {
        // consumed_at closes the earlier challenges: only the newest code works.
        jdbc.sql("""
                update iam.otp_challenge set consumed_at = ?
                where contact_id = ? and purpose = ? and consumed_at is null
                """).params(ts(now), contactId, purpose.name()).update();
        String code = "%06d".formatted(RANDOM.nextInt(1_000_000));
        Issued issued = insert(purpose, userId, contactId, d, code, now);
        var message = new OutboundMessage(d.channel(), d.address(), purpose.name(), Map.of("code", code));
        // If sending fails the change still stands; the user can ask for a new code after the cooldown.
        AfterCommit.run("send " + purpose + " code for challenge " + issued.id(), () -> messages.send(message));
        return issued;
    }

    /**
     * A challenge for a destination that belongs to no account (FR-AUTH-005 AC2). It is stored and counted like a
     * real one, so the answer, the send limits and later checks look the same, but its code is never sent and its
     * check never matches.
     */
    public Issued issueDecoy(Purpose purpose, Destination d, Instant now) {
        byte[] unguessable = new byte[32];
        RANDOM.nextBytes(unguessable);
        return insert(purpose, null, null, d, HexFormat.of().formatHex(unguessable), now);
    }

    /**
     * Counts one attempt and compares the code. Takes the destination lock first, so two accounts
     * cannot verify the same phone at the same time (BR-DAT-012).
     */
    public Check check(Purpose purpose, UUID challengeId, String code, Instant now) {
        var destination = jdbc.sql("select destination_hash from iam.otp_challenge where id = ? and purpose = ?")
                .params(challengeId, purpose.name()).query(String.class).optional();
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
        // A decoy has no user: its stored hash is of a random value, and even a match would not count.
        if (!hasher.matches(OTP_PURPOSE, challengeId + ":" + code, row.codeHash()) || row.userId() == null) {
            return new Check(Result.INVALID, row.userId(), row.contactId());
        }
        jdbc.sql("update iam.otp_challenge set consumed_at = ? where id = ?").params(ts(now), challengeId).update();
        return new Check(Result.MATCHED, row.userId(), row.contactId());
    }

    public String ipHash(String ip) {
        return hasher.ipHash(ip);
    }

    private Issued insert(Purpose purpose, UUID userId, UUID contactId, Destination d, String code, Instant now) {
        UUID id = Ids.newId(clock);
        Instant expiresAt = now.plus(TTL);
        jdbc.sql("""
                insert into iam.otp_challenge (id, purpose, channel, user_id, contact_id, destination_hash, code_hash,
                                               expires_at, ip_hash, created_at)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """).params(id, purpose.name(), d.channel().name(), userId, contactId, d.hash(),
                        hasher.hash(OTP_PURPOSE, id + ":" + code), ts(expiresAt), d.ipHash(), ts(now)).update();
        return new Issued(id, d.channel(), expiresAt, now.plus(RESEND_COOLDOWN));
    }

    private void lockDestination(String destinationHash) {
        jdbc.sql("select pg_advisory_xact_lock(hashtextextended(?, 0))").param(destinationHash).query().singleRow();
    }

    private static OffsetDateTime ts(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
