package vn.phsms.identity.internal.signin;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import vn.phsms.shared.Ids;

/**
 * Password sign-ins waiting for their second factor (SDS 06 §2.3, {@code iam.login_challenge}): valid 5 minutes,
 * 5 attempts, used once. Callers run inside a transaction.
 */
@Component
public class LoginChallenges {

    static final Duration TTL = Duration.ofMinutes(5);
    static final int MAX_ATTEMPTS = 5;

    private final JdbcClient jdbc;
    private final Clock clock;

    LoginChallenges(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    UUID create(UUID userId, String ipHash, Instant now) {
        UUID id = Ids.newId(clock);
        jdbc.sql("""
                insert into iam.login_challenge (id, user_id, expires_at, ip_hash, created_at) values (?, ?, ?, ?, ?)
                """).params(id, userId, ts(now.plus(TTL)), ipHash, ts(now)).update();
        return id;
    }

    /**
     * Counts one attempt on an open challenge and returns its user; empty when the challenge is unknown, used,
     * expired or out of attempts. The attempt counts even when the code then turns out wrong.
     */
    Optional<UUID> attempt(UUID challengeId, Instant now) {
        return jdbc.sql("""
                update iam.login_challenge set attempts = attempts + 1
                where id = ? and consumed_at is null and expires_at > ? and attempts < ?
                returning user_id
                """).params(challengeId, ts(now), MAX_ATTEMPTS).query(UUID.class).optional();
    }

    void consume(UUID challengeId, Instant now) {
        jdbc.sql("update iam.login_challenge set consumed_at = ? where id = ?").params(ts(now), challengeId).update();
    }

    /** A password reset makes pending second-factor steps of the old password useless. */
    public void cancelOpen(UUID userId, Instant now) {
        jdbc.sql("update iam.login_challenge set consumed_at = ? where user_id = ? and consumed_at is null")
                .params(ts(now), userId).update();
    }

    private static OffsetDateTime ts(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
