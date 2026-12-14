package vn.phsms.identity.internal.session;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The caller behind a verified access token; the principal of every authenticated request. {@code stepUpAt} is the
 * session's last step-up as stored when the request was verified, or null.
 */
public record VerifiedSession(UUID sessionId, UUID userId, ContextType contextType, List<String> amr, Instant authTime,
                              Instant stepUpAt) {

    /** BR-SEC-010: whether a step-up covers a sensitive action at {@code now} (5 minutes, SDS 06 §2.1). */
    public boolean steppedUp(Instant now) {
        return AuthSession.steppedUp(stepUpAt, now);
    }

    VerifiedSession withStepUpAt(Instant at) {
        return new VerifiedSession(sessionId, userId, contextType, amr, authTime, at);
    }
}
