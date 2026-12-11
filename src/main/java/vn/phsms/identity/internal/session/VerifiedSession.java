package vn.phsms.identity.internal.session;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The caller behind a verified access token; the principal of every authenticated request. */
public record VerifiedSession(UUID sessionId, UUID userId, ContextType contextType, List<String> amr, Instant authTime) {
}
