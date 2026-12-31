package vn.phsms.auth.config;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import jakarta.servlet.DispatcherType;
import java.time.Clock;
import java.time.Duration;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.AndRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import vn.phsms.auth.service.AccessTokens;

/**
 * The security filter chain: stateless, bearer-token only, and closed unless an endpoint is opened here. Role checks
 * sit on controllers with method security.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
class SecurityConfiguration {

    /** The endpoints that hand out access tokens, and those that sign out, also after the last one expired. */
    private static final RequestMatcher NEEDS_NO_ACCESS_TOKEN = new OrRequestMatcher(Stream.of(
                    "/api/v1/auth/staff/sign-in",
                    "/api/v1/auth/staff/refresh",
                    "/api/v1/auth/staff/sign-out",
                    "/api/v1/auth/customers/sign-in",
                    "/api/v1/auth/customers/refresh",
                    "/api/v1/auth/customers/sign-out")
            .<RequestMatcher>map(path -> PathPatternRequestMatcher.pathPattern(HttpMethod.POST, path))
            .toList());

    @Bean
    SigningKey signingKey(@Value("${phsms.security.jwt-signing-jwk}") String jwk) {
        return SigningKey.parse(jwk);
    }

    @Bean
    JwtEncoder jwtEncoder(SigningKey signingKey) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(signingKey.jwk())));
    }

    /** Accepts only ES256 tokens signed with our key and issued by us, checking expiry on the application clock. */
    @Bean
    JwtDecoder jwtDecoder(SigningKey signingKey, Clock clock) {
        var decoder = NimbusJwtDecoder.withJwkSource(
                        new ImmutableJWKSet<>(new JWKSet(signingKey.jwk().toPublicJWK())))
                .jwsAlgorithm(SignatureAlgorithm.ES256)
                .build();
        // No clock skew: the same clock issues and checks tokens, so a token lasts exactly its 15 minutes.
        var timestamps = new JwtTimestampValidator(Duration.ZERO);
        timestamps.setClock(clock);
        decoder.setJwtValidator(
                new DelegatingOAuth2TokenValidator<>(timestamps, new JwtIssuerValidator(AccessTokens.ISSUER)));
        return decoder;
    }

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http, ProblemDetailsSecurityHandler problemDetails, ActorAuthenticationConverter actors) {
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests.dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()
                        .requestMatchers(NEEDS_NO_ACCESS_TOKEN)
                        .permitAll()
                        // Signed by PayOS instead.
                        .requestMatchers(HttpMethod.POST, "/api/v1/payos-webhooks")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/v3/api-docs", "/v3/api-docs/**")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**")
                        .permitAll()
                        .requestMatchers(livenessAndReadiness())
                        .permitAll()
                        .anyRequest()
                        .authenticated())
                .exceptionHandling(exceptions ->
                        exceptions.authenticationEntryPoint(problemDetails).accessDeniedHandler(problemDetails))
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .bearerTokenResolver(accessTokenResolver())
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(actors))
                        .authenticationEntryPoint(problemDetails)
                        .accessDeniedHandler(problemDetails));
        return http.build();
    }

    /**
     * What tells whoever runs the API whether it is up. {@code EndpointRequest} matches on the management port only,
     * but also the overall health and the components below each of the two.
     */
    private static RequestMatcher livenessAndReadiness() {
        return new AndRequestMatcher(
                EndpointRequest.to(HealthEndpoint.class),
                new OrRequestMatcher(
                        PathPatternRequestMatcher.pathPattern(HttpMethod.GET, "/actuator/health/liveness"),
                        PathPatternRequestMatcher.pathPattern(HttpMethod.GET, "/actuator/health/readiness")));
    }

    /**
     * Reads the access token from the {@code Authorization} header, except where one is handed out or a Sign-In ends: a
     * client that sends the last one along with every request could neither refresh nor sign out once it expired.
     */
    private static BearerTokenResolver accessTokenResolver() {
        var header = new DefaultBearerTokenResolver();
        return request -> NEEDS_NO_ACCESS_TOKEN.matches(request) ? null : header.resolve(request);
    }
}
