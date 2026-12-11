package vn.phsms.identity.internal.session;

import java.text.ParseException;
import java.time.Clock;

import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Session settings: the access-token signing key and the session lifetimes (SDS 06 §2.2). */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SessionLifetimes.class)
class SessionConfiguration {

    /** ES256 signing key as a private P-256 JWK with a {@code kid}, from the secret store (NFR-SEC-10). */
    @Bean
    AccessTokens accessTokens(@Value("${phsms.security.jwt.signing-jwk}") String jwk, Clock clock) {
        ECKey key;
        try {
            key = ECKey.parse(jwk);
        } catch (ParseException e) {
            throw new IllegalStateException("phsms.security.jwt.signing-jwk is not a JWK", e);
        }
        if (!Curve.P_256.equals(key.getCurve()) || !key.isPrivate() || key.getKeyID() == null) {
            throw new IllegalStateException("phsms.security.jwt.signing-jwk must be a private P-256 JWK with a kid");
        }
        return new AccessTokens(key, clock);
    }
}
