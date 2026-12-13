package vn.phsms.identity.internal.web;

import java.io.IOException;
import java.util.Set;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import vn.phsms.shared.web.Problems;

/**
 * CSRF defence for the two endpoints that act on the ambient refresh cookie (SDS 06 §3): they require
 * {@code X-PHSMS-CSRF: 1}, which a cross-site form cannot send and which forces a CORS preflight, and an
 * {@code Origin} from the allow-list. Anything else is {@code 403 FORBIDDEN} before the cookie is touched.
 */
final class CookieEndpointGuard extends OncePerRequestFilter {

    static final String CSRF_HEADER = "X-PHSMS-CSRF";
    private static final RequestMatcher GUARDED = AuthPaths.any(AuthPaths.REFRESH, AuthPaths.LOGOUT);

    private final Set<String> allowedOrigins;
    private final Problems problems;

    CookieEndpointGuard(Set<String> allowedOrigins, Problems problems) {
        this.allowedOrigins = allowedOrigins;
        this.problems = problems;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !GUARDED.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (!"1".equals(request.getHeader(CSRF_HEADER))) {
            Rejections.forbidden(problems, request, response, "missing " + CSRF_HEADER);
            return;
        }
        if (origin == null || !allowedOrigins.contains(origin)) {
            Rejections.forbidden(problems, request, response, "origin not allowed: " + origin);
            return;
        }
        chain.doFilter(request, response);
    }
}
