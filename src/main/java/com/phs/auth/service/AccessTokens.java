package com.phs.auth.service;

import com.phs.auth.dto.AccessTokenResponse;
import com.phs.shared.Actor;
import java.time.Clock;
import java.time.Duration;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/** Issues the API's own ES256-signed access tokens. The subject is the actor's id; the {@code role} claim its role. */
@Component
public class AccessTokens {

    public static final String ISSUER = "phs";
    public static final String ROLE_CLAIM = "role";
    static final Duration LIFETIME = Duration.ofMinutes(15);

    private final JwtEncoder encoder;
    private final Clock clock;

    AccessTokens(JwtEncoder encoder, Clock clock) {
        this.encoder = encoder;
        this.clock = clock;
    }

    public AccessTokenResponse issue(Actor actor) {
        var now = clock.instant();
        var claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(actor.id().toString())
                .issuedAt(now)
                .expiresAt(now.plus(LIFETIME))
                .claim(ROLE_CLAIM, actor.role().name())
                .build();
        var header = JwsHeader.with(SignatureAlgorithm.ES256).build();
        var token = encoder.encode(JwtEncoderParameters.from(header, claims));
        return new AccessTokenResponse(token.getTokenValue(), "Bearer", LIFETIME.toSeconds());
    }
}
