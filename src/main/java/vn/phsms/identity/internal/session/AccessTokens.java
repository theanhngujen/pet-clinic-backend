package vn.phsms.identity.internal.session;

import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.BadJOSEException;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;

import vn.phsms.shared.Ids;

/**
 * ES256 access tokens valid 5 minutes (SDS 06 §2.2). Claims: {@code sub}, {@code sid}, {@code ctx},
 * {@code amr}, {@code auth_time}; permissions are never in the token. Reading accepts ES256 with this key
 * only, so {@code alg=none} and HMAC tokens fail before any claim is read (TC-SEC-059).
 */
final class AccessTokens {

    static final Duration TTL = Duration.ofMinutes(5);
    private static final String ISSUER = "urn:phsms:api";
    private static final String AUDIENCE = "urn:phsms:api";

    /** A token this API signed, with its expiry; whether it is still usable is the caller's decision. */
    record Genuine(VerifiedSession session, Instant expiresAt) {
    }

    private final ECKey key;
    private final ECDSASigner signer;
    private final DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
    private final Clock clock;

    AccessTokens(ECKey key, Clock clock) {
        this.key = key;
        this.clock = clock;
        try {
            this.signer = new ECDSASigner(key);
        } catch (JOSEException e) {
            throw new IllegalStateException("access-token signing key is unusable", e);
        }
        processor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.ES256,
                new ImmutableJWKSet<>(new JWKSet(key.toPublicJWK()))));
        processor.setJWTClaimsSetVerifier((claims, context) -> {
            // Claims are checked in read(), on the application clock.
        });
    }

    /** Signs a token for the session, expiring {@link #TTL} after {@code now}. */
    String issue(UUID sessionId, UUID userId, ContextType context, List<String> amr, Instant authTime, Instant now) {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .audience(List.of(AUDIENCE))
                .subject(userId.toString())
                .jwtID(Ids.newId(clock).toString())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plus(TTL)))
                .claim("sid", sessionId.toString())
                .claim("ctx", Map.of("type", context.name()))
                .claim("amr", amr)
                .claim("auth_time", authTime.getEpochSecond())
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.ES256).keyID(key.getKeyID()).build(), claims);
        try {
            jwt.sign(signer);
        } catch (JOSEException e) {
            throw new IllegalStateException("access token could not be signed", e);
        }
        return jwt.serialize();
    }

    /** The token's session if this API signed it for this audience; empty for anything else. */
    Optional<Genuine> read(String token) {
        if (token == null) {
            return Optional.empty();
        }
        try {
            JWTClaimsSet claims = processor.process(token, null);
            if (!ISSUER.equals(claims.getIssuer()) || claims.getAudience() == null
                    || !claims.getAudience().contains(AUDIENCE) || claims.getExpirationTime() == null) {
                return Optional.empty();
            }
            Map<String, Object> ctx = claims.getJSONObjectClaim("ctx");
            var session = new VerifiedSession(UUID.fromString(claims.getStringClaim("sid")),
                    UUID.fromString(claims.getSubject()), ContextType.valueOf((String) ctx.get("type")),
                    List.copyOf(claims.getStringListClaim("amr")),
                    Instant.ofEpochSecond(claims.getLongClaim("auth_time")), null);
            return Optional.of(new Genuine(session, claims.getExpirationTime().toInstant()));
        } catch (ParseException | BadJOSEException | JOSEException | RuntimeException e) {
            return Optional.empty();
        }
    }
}
