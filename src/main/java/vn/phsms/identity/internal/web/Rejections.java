package vn.phsms.identity.internal.web;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import vn.phsms.shared.web.Problems;

/**
 * Requests the security chain refuses before any controller runs. Each is logged at WARN (SDS 05 §7.1),
 * since no exception handler sees them.
 */
final class Rejections {

    private static final Logger log = LoggerFactory.getLogger(Rejections.class);

    private Rejections() {
    }

    static void forbidden(Problems problems, HttpServletRequest request, HttpServletResponse response, String reason)
            throws IOException {
        log.warn("403 FORBIDDEN {} {}: {}", request.getMethod(), request.getRequestURI(), reason);
        problems.write(request, response, 403, "FORBIDDEN");
    }

    static void rateLimited(Problems problems, HttpServletRequest request, HttpServletResponse response, String reason)
            throws IOException {
        log.warn("429 RATE_LIMITED {} {}: {}", request.getMethod(), request.getRequestURI(), reason);
        problems.write(request, response, 429, "RATE_LIMITED");
    }
}
