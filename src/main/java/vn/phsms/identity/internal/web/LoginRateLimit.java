package vn.phsms.identity.internal.web;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import vn.phsms.shared.web.Problems;

/**
 * Sign-in, second-factor, step-up and TOTP-enrolment attempts (all take a password or code) per client address,
 * each operation with its own one-minute fixed window
 * (SDS 06 §9: 10 / min / IP, PROPOSED).
 * In process, as SDS 11 DA-03 allows for one instance. The per-identifier limit is the account lockout
 * (SDS 06 §2.1 aligns it with N). Every answer carries {@code RateLimit-*} headers (SDS 04 §4).
 */
final class LoginRateLimit extends OncePerRequestFilter {

    static final Duration WINDOW = Duration.ofMinutes(1);
    private static final RequestMatcher LIMITED = new OrRequestMatcher(AuthPaths.post(AuthPaths.LOGIN),
            AuthPaths.post(AuthPaths.LOGIN_SECOND_FACTOR), AuthPaths.post(AuthPaths.STEP_UP),
            AuthPaths.post(AuthPaths.TOTP_ENROLMENT));
    /** Above this many tracked addresses, finished windows are dropped. */
    private static final int PRUNE_ABOVE = 10_000;

    private record Window(Instant start, int count) {
    }

    private final int limit;
    private final Clock clock;
    private final Problems problems;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    LoginRateLimit(int limit, Clock clock, Problems problems) {
        this.limit = limit;
        this.clock = clock;
        this.problems = problems;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !LIMITED.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Instant now = clock.instant();
        if (windows.size() > PRUNE_ABOVE) {
            windows.values().removeIf(w -> !now.isBefore(w.start().plus(WINDOW)));
        }
        Window window = windows.compute(request.getRequestURI() + " " + request.getRemoteAddr(), (ip, w) ->
                w == null || !now.isBefore(w.start().plus(WINDOW)) ? new Window(now, 1) : new Window(w.start(), w.count() + 1));
        long reset = Math.max(1, Duration.between(now, window.start().plus(WINDOW)).toSeconds());
        response.setHeader("RateLimit-Limit", String.valueOf(limit));
        response.setHeader("RateLimit-Remaining", String.valueOf(Math.max(0, limit - window.count())));
        response.setHeader("RateLimit-Reset", String.valueOf(reset));
        if (window.count() > limit) {
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(reset));
            Rejections.rateLimited(problems, request, response, "sign-in attempts from " + request.getRemoteAddr());
            return;
        }
        chain.doFilter(request, response);
    }
}
