package vn.phsms.auth.service;

import java.time.Clock;
import java.time.Duration;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;
import vn.phsms.auth.dto.AccessTokenResponse;
import vn.phsms.shared.Actor;

/** Issues the API's own ES256-signed access tokens. The subject is the actor's id; the {@code role} claim its role. */
@Component
public class AccessTokens {

    public static final String ISSUER = "phsms";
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
