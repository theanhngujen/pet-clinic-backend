package vn.phsms.identity.internal;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;

/**
 * Claim checks on access tokens (TC-SEC-059). Expiry uses the application clock without skew: the API is
 * both issuer and audience, so there is no clock difference to tolerate.
 */
final class TokenValidators {

    /** Error code of a token past its {@code exp}; reported as TOKEN_EXPIRED. */
    static final String EXPIRED = "token_expired";
    /** Error code of a token whose session was revoked or ended; reported as SESSION_REVOKED. */
    static final String SESSION_REVOKED = "session_revoked";

    private TokenValidators() {
    }

    static OAuth2TokenValidator<Jwt> accessToken(Clock clock, Sessions sessions) {
        return new DelegatingOAuth2TokenValidator<>(List.of(
                new JwtIssuerValidator(AccessTokens.ISSUER),
                new JwtClaimValidator<List<String>>("aud", aud -> aud != null && aud.contains(AccessTokens.AUDIENCE)),
                expiry(clock),
                session(sessions)));
    }

    private static OAuth2TokenValidator<Jwt> expiry(Clock clock) {
        return jwt -> {
            Instant expiresAt = jwt.getExpiresAt();
            if (expiresAt == null) {
                return invalid("exp is required");
            }
            return clock.instant().isBefore(expiresAt)
                    ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(new OAuth2Error(EXPIRED, "token expired", null));
        };
    }

    private static OAuth2TokenValidator<Jwt> session(Sessions sessions) {
        return jwt -> {
            UUID sid;
            try {
                sid = UUID.fromString(jwt.getClaimAsString("sid"));
            } catch (IllegalArgumentException | NullPointerException e) {
                return invalid("sid is required");
            }
            return sessions.isActive(sid)
                    ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(new OAuth2Error(SESSION_REVOKED, "session ended", null));
        };
    }

    private static OAuth2TokenValidatorResult invalid(String description) {
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", description, null));
    }
}
