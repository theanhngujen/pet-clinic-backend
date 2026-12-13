package vn.phsms.identity.internal.web;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.DefaultCorsProcessor;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import vn.phsms.shared.web.Problems;

/**
 * CORS for the browser frontend (SDS 04 §8): exact origins only, credentials allowed for the refresh cookie.
 * Webhooks are server-to-server, so any browser origin is refused there.
 */
final class CorsSettings {

    static final List<String> METHODS = List.of("GET", "POST", "PATCH", "PUT", "OPTIONS");
    static final List<String> REQUEST_HEADERS = List.of("Authorization", "Content-Type", "Accept-Language",
            "Idempotency-Key", "If-Match", "If-None-Match", "X-Request-Id", CookieEndpointGuard.CSRF_HEADER);
    static final List<String> EXPOSED_HEADERS = List.of("ETag", "Location", "X-Request-Id", "Retry-After",
            "RateLimit-Limit", "RateLimit-Remaining", "RateLimit-Reset", "Deprecation", "Sunset");

    private CorsSettings() {
    }

    static CorsFilter filter(Set<String> allowedOrigins, Problems problems) {
        CorsConfiguration api = new CorsConfiguration();
        api.setAllowedOrigins(List.copyOf(allowedOrigins));
        api.setAllowedMethods(METHODS);
        api.setAllowedHeaders(REQUEST_HEADERS);
        api.setExposedHeaders(EXPOSED_HEADERS);
        api.setAllowCredentials(true);
        api.setMaxAge(Duration.ofMinutes(10));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        // First match wins: an empty configuration allows no origin, so browser calls are rejected.
        source.registerCorsConfiguration("/api/v1/webhooks/**", new CorsConfiguration());
        source.registerCorsConfiguration("/api/v1/**", api);

        CorsFilter filter = new CorsFilter(source);
        filter.setCorsProcessor(new ProblemCorsProcessor(problems));
        return filter;
    }

    /** Rejected CORS requests get the usual 403 problem instead of a plain-text body. */
    private static final class ProblemCorsProcessor extends DefaultCorsProcessor {

        private final Problems problems;

        ProblemCorsProcessor(Problems problems) {
            this.problems = problems;
        }

        @Override
        protected void rejectRequest(ServerHttpResponse response) throws IOException {
            if (response instanceof ServletServerHttpResponse servlet) {
                HttpServletRequest request = currentRequest();
                if (request != null) {
                    Rejections.forbidden(problems, request, servlet.getServletResponse(),
                            "CORS rejected for origin " + request.getHeader("Origin"));
                    return;
                }
            }
            super.rejectRequest(response);
        }

        private static HttpServletRequest currentRequest() {
            // RequestContextFilter runs before the security chain, so the request is bound here.
            return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes s ? s.getRequest() : null;
        }
    }
}
