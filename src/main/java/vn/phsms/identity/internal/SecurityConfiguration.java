package vn.phsms.identity.internal;

import java.text.ParseException;
import java.time.Clock;
import java.util.Set;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.CorsFilter;

import vn.phsms.shared.web.Problems;

/** Filter chain for the public API (SDS 06 §1, ADR-005): stateless bearer tokens, no server-side HTTP session. */
@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

    /** ES256 signing key as a private EC JWK with a {@code kid}, from the secret store (NFR-SEC-10). */
    @Bean
    ECKey accessTokenSigningKey(@Value("${phsms.security.jwt.signing-jwk}") String jwk) {
        try {
            ECKey key = ECKey.parse(jwk);
            if (!Curve.P_256.equals(key.getCurve()) || !key.isPrivate() || key.getKeyID() == null) {
                throw new IllegalStateException("phsms.security.jwt.signing-jwk must be a private P-256 JWK with a kid");
            }
            return key;
        } catch (ParseException e) {
            throw new IllegalStateException("phsms.security.jwt.signing-jwk is not a JWK", e);
        }
    }

    @Bean
    JwtEncoder jwtEncoder(ECKey key) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
    }

    /** Accepts ES256 only, so {@code alg=none} and HMAC tokens fail before any claim is read (TC-SEC-059). */
    @Bean
    JwtDecoder jwtDecoder(ECKey key, Clock clock, Sessions sessions) {
        DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
        processor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.ES256,
                new ImmutableJWKSet<>(new JWKSet(key.toPublicJWK()))));
        processor.setJWTClaimsSetVerifier((claims, context) -> {
            // Claims are checked by the Spring validators below.
        });
        NimbusJwtDecoder decoder = new NimbusJwtDecoder(processor);
        decoder.setJwtValidator(TokenValidators.accessToken(clock, sessions));
        return decoder;
    }

    /** Only in a servlet application; database-only contexts have no web layer. */
    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    SecurityFilterChain apiSecurity(HttpSecurity http, JwtDecoder decoder, Problems problems,
                                    @Value("${phsms.cors.allowed-origins}") Set<String> allowedOrigins,
                                    @Value("${phsms.security.login.per-ip-per-minute:10}") int loginsPerMinute, Clock clock)
            throws Exception {
        var unauthenticated = new ProblemAuthenticationEntryPoint(problems);
        http.securityMatcher("/api/v1/**")
                .addFilterAt(CorsSettings.filter(allowedOrigins, problems), CorsFilter.class)
                .addFilterBefore(new CookieEndpointGuard(allowedOrigins, problems), AuthorizationFilter.class)
                .addFilterBefore(new LoginRateLimit(loginsPerMinute, clock, problems), AuthorizationFilter.class)
                .csrf(c -> c.disable())
                .httpBasic(b -> b.disable())
                .formLogin(f -> f.disable())
                .logout(l -> l.disable())
                .requestCache(r -> r.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a.requestMatchers(AuthPaths.PUBLIC).permitAll().anyRequest().authenticated())
                .exceptionHandling(e -> e.authenticationEntryPoint(unauthenticated)
                        .accessDeniedHandler((request, response, denied) ->
                                Rejections.forbidden(problems, request, response, denied.getMessage())))
                .oauth2ResourceServer(o -> o.jwt(j -> j.decoder(decoder)).authenticationEntryPoint(unauthenticated)
                        .bearerTokenResolver(bearerTokenOutsidePublicPaths()));
        return http.build();
    }

    /**
     * Public operations ignore an {@code Authorization} header: the frontend sends its (possibly expired)
     * access token on every call, and that must not block {@code /auth/refresh} (SDS 04 FI-03, FI-04).
     */
    private static BearerTokenResolver bearerTokenOutsidePublicPaths() {
        RequestMatcher publicPaths = AuthPaths.any(AuthPaths.PUBLIC);
        DefaultBearerTokenResolver bearer = new DefaultBearerTokenResolver();
        return request -> publicPaths.matches(request) ? null : bearer.resolve(request);
    }
}
