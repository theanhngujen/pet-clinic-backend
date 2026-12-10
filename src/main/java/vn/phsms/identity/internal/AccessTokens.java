package vn.phsms.identity.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import vn.phsms.shared.Ids;

/**
 * ES256 access tokens valid 5 minutes (SDS 06 §2.2). Claims: {@code sub}, {@code sid}, {@code ctx},
 * {@code amr}, {@code auth_time}; permissions are never in the token.
 */
@Component
class AccessTokens {

    static final Duration TTL = Duration.ofMinutes(5);
    static final String ISSUER = "urn:phsms:api";
    static final String AUDIENCE = "urn:phsms:api";

    private final JwtEncoder encoder;
    private final Clock clock;

    AccessTokens(JwtEncoder encoder, Clock clock) {
        this.encoder = encoder;
        this.clock = clock;
    }

    String issue(Sessions.Session session) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .audience(List.of(AUDIENCE))
                .subject(session.userId().toString())
                .id(Ids.newId(clock).toString())
                .issuedAt(now)
                .expiresAt(now.plus(TTL))
                .claim("sid", session.id().toString())
                .claim("ctx", Map.of("type", session.contextType().name()))
                .claim("amr", session.amr())
                .claim("auth_time", session.authTime().getEpochSecond())
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.ES256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
