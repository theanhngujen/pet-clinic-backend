package vn.phsms.identity.internal.session;

import java.time.Instant;
import java.util.UUID;

/** An active session as its owner sees it (FR-AUTH-007): no token, no address. */
public record SessionInfo(UUID sessionId, ContextType contextType, Instant createdAt, Instant expiresAt,
                          String userAgent) {
}
