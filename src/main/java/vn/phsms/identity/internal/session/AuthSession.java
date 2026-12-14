package vn.phsms.identity.internal.session;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * One session (SDS 06 §2.2–2.3): one active context, idle and absolute limits, and its refresh-token family. Reuse
 * of a used token ends the whole family, also for concurrent refreshes (Q42). It owns these rules (Q09); storage and
 * token handling stay in {@link Sessions}.
 */
final class AuthSession {

    /** What presenting a refresh token did. */
    enum Refresh {
        /** The token was fresh: rotate it and issue new tokens. */
        ROTATED,
        /** The token was already used: a copy is in other hands, and this call ended the session. */
        REUSE_DETECTED,
        /** The session had already ended, timed out or been revoked: sign in again. */
        ENDED
    }

    static final String LOGOUT = "LOGOUT";
    static final String REFRESH_TOKEN_REUSE = "REFRESH_TOKEN_REUSE";
    static final String PASSWORD_RESET = "PASSWORD_RESET";
    static final String USER_REVOKED = "USER_REVOKED";
    /** How long a step-up counts for sensitive actions (SDS 06 §2.1, BR-SEC-010). */
    static final Duration STEP_UP_VALIDITY = Duration.ofMinutes(5);

    private final UUID id;
    private final UUID userId;
    private final ContextType contextType;
    private final List<String> amr;
    private final Instant authTime;
    private final Instant absoluteExpiresAt;
    private Instant idleExpiresAt;
    private Instant stepUpAt;
    private Instant revokedAt;
    private String revokeReason;

    AuthSession(UUID id, UUID userId, ContextType contextType, List<String> amr, Instant authTime,
                Instant idleExpiresAt, Instant absoluteExpiresAt, Instant stepUpAt, Instant revokedAt,
                String revokeReason) {
        this.id = Objects.requireNonNull(id);
        this.userId = Objects.requireNonNull(userId);
        this.contextType = Objects.requireNonNull(contextType);
        this.amr = List.copyOf(amr);
        this.authTime = Objects.requireNonNull(authTime);
        this.idleExpiresAt = Objects.requireNonNull(idleExpiresAt);
        this.absoluteExpiresAt = Objects.requireNonNull(absoluteExpiresAt);
        this.stepUpAt = stepUpAt;
        this.revokedAt = revokedAt;
        this.revokeReason = revokeReason;
    }

    static AuthSession start(UUID id, UUID userId, ContextType context, List<String> amr, Instant now, Duration idle,
                             Duration absolute) {
        Instant absoluteExpiresAt = now.plus(absolute);
        return new AuthSession(id, userId, context, amr, now, min(now.plus(idle), absoluteExpiresAt),
                absoluteExpiresAt, null, null, null);
    }

    /** Presents one of this family's refresh tokens; {@code idle} is the context's idle limit. */
    Refresh refresh(boolean tokenAlreadyUsed, Instant now, Duration idle) {
        if (tokenAlreadyUsed) {
            return revoke(REFRESH_TOKEN_REUSE, now) ? Refresh.REUSE_DETECTED : Refresh.ENDED;
        }
        if (revokedAt != null || !now.isBefore(idleExpiresAt) || !now.isBefore(absoluteExpiresAt)) {
            return Refresh.ENDED;
        }
        idleExpiresAt = min(now.plus(idle), absoluteExpiresAt);
        return Refresh.ROTATED;
    }

    /** FR-AUTH-007 logout; true when this call ended the session. */
    boolean end(Instant now) {
        return revoke(LOGOUT, now);
    }

    /** FR-AUTH-005 AC1: a password reset ends every session of the user; true when this call ended it. */
    boolean endForPasswordReset(Instant now) {
        return revoke(PASSWORD_RESET, now);
    }

    /** FR-AUTH-007: the user ended this session from another device, or from this one; true when this call ended it. */
    boolean endByUser(Instant now) {
        return revoke(USER_REVOKED, now);
    }

    /** Not revoked and within both limits. */
    boolean isActive(Instant now) {
        return revokedAt == null && now.isBefore(idleExpiresAt) && now.isBefore(absoluteExpiresAt);
    }

    /**
     * BR-SEC-010: the user has just given password and second factor again. Returns until when sensitive actions
     * are allowed. Only an active session can step up.
     */
    Instant stepUp(Instant now) {
        if (!isActive(now)) {
            throw new IllegalStateException("Session " + id + " has ended");
        }
        stepUpAt = now;
        return now.plus(STEP_UP_VALIDITY);
    }

    /** Whether a step-up at {@code stepUpAt} still covers a sensitive action at {@code now}. */
    static boolean steppedUp(Instant stepUpAt, Instant now) {
        return stepUpAt != null && !now.isBefore(stepUpAt) && now.isBefore(stepUpAt.plus(STEP_UP_VALIDITY));
    }

    UUID id() {
        return id;
    }

    UUID userId() {
        return userId;
    }

    ContextType contextType() {
        return contextType;
    }

    List<String> amr() {
        return amr;
    }

    Instant authTime() {
        return authTime;
    }

    Instant idleExpiresAt() {
        return idleExpiresAt;
    }

    Instant absoluteExpiresAt() {
        return absoluteExpiresAt;
    }

    Instant stepUpAt() {
        return stepUpAt;
    }

    Instant revokedAt() {
        return revokedAt;
    }

    String revokeReason() {
        return revokeReason;
    }

    private boolean revoke(String reason, Instant now) {
        if (revokedAt != null) {
            return false;
        }
        revokedAt = now;
        revokeReason = reason;
        return true;
    }

    private static Instant min(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }
}
