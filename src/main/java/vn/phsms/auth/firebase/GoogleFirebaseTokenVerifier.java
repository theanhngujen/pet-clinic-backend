package vn.phsms.auth.firebase;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtIssuedAtValidator;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import vn.phsms.shared.DomainException;

/**
 * Verifies Firebase ID tokens as Firebase documents for verifying them without its Admin SDK: an RS256 signature by
 * one of Google's published keys, the Firebase project as audience and in the issuer, a non-empty subject, and
 * issued-at, authentication and expiry times that hold on the application clock. Google's keys are fetched and cached
 * on first use.
 */
@Component
class GoogleFirebaseTokenVerifier implements FirebaseTokenVerifier {

    private static final Logger log = LoggerFactory.getLogger(GoogleFirebaseTokenVerifier.class);

    private static final String GOOGLE_KEYS_URI =
            "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
    private static final String PHONE_NUMBER_CLAIM = "phone_number";
    /** When the user authenticated with Firebase, which must have passed. */
    private static final String AUTH_TIME_CLAIM = "auth_time";
    /** Tolerates small differences between Google's clock and ours. */
    private static final Duration CLOCK_SKEW = Duration.ofMinutes(1);

    private final JwtDecoder decoder;

    GoogleFirebaseTokenVerifier(@Value("${phsms.firebase.project-id}") String projectId, Clock clock) {
        var decoder = NimbusJwtDecoder.withJwkSetUri(GOOGLE_KEYS_URI)
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();
        var timestamps = new JwtTimestampValidator(CLOCK_SKEW);
        timestamps.setClock(clock);
        var issuedAt = new JwtIssuedAtValidator(true);
        issuedAt.setClockSkew(CLOCK_SKEW);
        issuedAt.setClock(clock);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                timestamps,
                issuedAt,
                new JwtIssuerValidator("https://securetoken.google.com/" + projectId),
                new JwtAudienceValidator(projectId),
                new JwtClaimValidator<String>(JwtClaimNames.SUB, subject -> subject != null && !subject.isBlank()),
                new JwtClaimValidator<Object>(AUTH_TIME_CLAIM, authTime -> isPast(authTime, clock))));
        this.decoder = decoder;
    }

    /** Whether the {@code auth_time} claim, in seconds since the epoch, is a time that has passed. */
    private static boolean isPast(@Nullable Object authTime, Clock clock) {
        var latest = clock.instant().plus(CLOCK_SKEW);
        return switch (authTime) {
            case Number seconds -> !Instant.ofEpochSecond(seconds.longValue()).isAfter(latest);
            case Instant instant -> !instant.isAfter(latest);
            case null, default -> false;
        };
    }

    @Override
    public Optional<String> verifiedPhoneNumber(String idToken) {
        try {
            var token = decoder.decode(idToken);
            return Optional.ofNullable(token.getClaimAsString(PHONE_NUMBER_CLAIM));
        } catch (BadJwtException e) {
            // Neither the token nor its claims are logged: they hold the phone number.
            log.debug(
                    "Rejected a Firebase ID token that is not valid: {}",
                    e.getClass().getSimpleName());
            return Optional.empty();
        } catch (JwtException e) {
            throw new DomainException(
                    "firebase-unavailable",
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Firebase ID tokens cannot be verified right now; try again later",
                    e);
        }
    }
}
