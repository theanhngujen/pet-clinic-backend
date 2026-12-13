package vn.phsms.identity.internal.web;

import java.time.Clock;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.CorsFilter;

import vn.phsms.identity.internal.session.SessionAuthenticationManager;
import vn.phsms.shared.web.Problems;

/**
 * Filter chain for the public API (SDS 06 §1, ADR-005): stateless bearer tokens, no server-side HTTP session.
 * Bearer tokens are verified by the session module.
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

    /** Only in a servlet application; database-only contexts have no web layer. */
    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    SecurityFilterChain apiSecurity(HttpSecurity http, SessionAuthenticationManager sessions, Problems problems,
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
                .oauth2ResourceServer(o -> o.authenticationManagerResolver(request -> sessions)
                        .authenticationEntryPoint(unauthenticated)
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
