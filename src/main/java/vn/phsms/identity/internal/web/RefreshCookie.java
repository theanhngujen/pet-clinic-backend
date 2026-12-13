package vn.phsms.identity.internal.web;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.ResponseCookie;

/**
 * The refresh-token cookie (SDS 06 §2.2, OD-03 same-site subdomains): host-only on the API domain,
 * {@code HttpOnly; Secure; SameSite=Strict; Path=/api/v1/auth}, so JavaScript never sees it and only the
 * auth endpoints receive it.
 */
final class RefreshCookie {

    static final String NAME = "__Secure-phsms_rt";
    static final String PATH = "/api/v1/auth";

    private RefreshCookie() {
    }

    static String read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        return Arrays.stream(cookies).filter(c -> NAME.equals(c.getName())).map(Cookie::getValue)
                .filter(v -> v != null && !v.isBlank()).findFirst().orElse(null);
    }

    static String set(String token, Instant expiresAt, Clock clock) {
        return base(token).maxAge(Duration.between(clock.instant(), expiresAt)).build().toString();
    }

    static String clear() {
        return base("").maxAge(0).build().toString();
    }

    private static ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(NAME, value).httpOnly(true).secure(true).sameSite("Strict").path(PATH);
    }
}
