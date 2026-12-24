package vn.phsms.auth.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A refresh token of a Sign-In, known only by its hash. It is spent on its first use and stays on record, so that using
 * it again is noticed.
 */
@Entity
@Table(schema = "auth", name = "refresh_token")
public class RefreshToken {

    public static final Duration LIFETIME = Duration.ofDays(30);

    /** How long a spent token still works: two tabs may refresh at once, and an answer may be lost on the way. */
    private static final Duration GRACE_PERIOD = Duration.ofSeconds(30);

    @Id
    private UUID id;

    private UUID signInId;

    private String tokenHash;

    private Instant expiresAt;

    private @Nullable Instant firstUsedAt;

    protected RefreshToken() {
        // For JPA.
    }

    private RefreshToken(UUID signInId, String tokenHash, Instant expiresAt) {
        this.id = UUID.randomUUID();
        this.signInId = signInId;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    public static RefreshToken issue(UUID signInId, String tokenHash, Instant now) {
        return new RefreshToken(signInId, tokenHash, now.plus(LIFETIME));
    }

    /**
     * The latest expiry of the refresh tokens that can be deleted at {@code now}. One first used right before it
     * expired still works for the rest of its grace period.
     */
    public static Instant latestExpiryToDelete(Instant now) {
        return now.minus(GRACE_PERIOD);
    }

    /** Uses the token, which spends it if it was not spent yet. */
    public Use use(Instant now) {
        if (firstUsedAt != null && !now.isAfter(firstUsedAt.plus(GRACE_PERIOD))) {
            return Use.ACCEPTED;
        }
        if (!now.isBefore(expiresAt)) {
            return Use.EXPIRED;
        }
        if (firstUsedAt != null) {
            return Use.REUSED;
        }
        firstUsedAt = now;
        return Use.ACCEPTED;
    }

    /** What came of using a refresh token. */
    public enum Use {
        ACCEPTED,
        EXPIRED,
        /** It was spent too long ago for a repeated request, so someone else may hold a copy. */
        REUSED
    }

    public UUID signInId() {
        return signInId;
    }
}
