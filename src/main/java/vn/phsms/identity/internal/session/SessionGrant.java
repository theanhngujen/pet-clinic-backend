package vn.phsms.identity.internal.session;

import java.time.Instant;

/**
 * What a client receives when a session starts or refreshes: a signed access token and a refresh token
 * (given out once; only its hash is stored), each with its expiry, and the session's active context.
 */
public record SessionGrant(String accessToken, Instant accessExpiresAt, String refreshToken, Instant refreshExpiresAt,
                           ContextType contextType) {
}
