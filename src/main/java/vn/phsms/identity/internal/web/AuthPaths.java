package vn.phsms.identity.internal.web;

import java.util.Arrays;

import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/** Paths of the auth operations (SDS 04 §7), matched the way Spring Security matches its own rules. */
final class AuthPaths {

    static final String LOGIN = "/api/v1/auth/login";
    static final String REFRESH = "/api/v1/auth/refresh";
    static final String LOGOUT = "/api/v1/auth/logout";
    static final String LOGIN_SECOND_FACTOR = "/api/v1/auth/login/2fa";
    static final String STEP_UP = "/api/v1/auth/step-up";
    /** Takes the password again (THR-12), so it is rate limited like sign-in. */
    static final String TOTP_ENROLMENT = "/api/v1/me/2fa/totp";

    /** Operations the contract declares with {@code security: []} or the refresh cookie (SDS 04 §2). */
    static final String[] PUBLIC = {
            "/api/v1/auth/register", "/api/v1/auth/verifications/**", LOGIN, LOGIN_SECOND_FACTOR,
            "/api/v1/auth/password-resets/**", REFRESH, LOGOUT, "/api/v1/public/**", "/api/v1/webhooks/**"};

    private AuthPaths() {
    }

    static RequestMatcher any(String... patterns) {
        return new OrRequestMatcher(Arrays.stream(patterns)
                .map(p -> (RequestMatcher) PathPatternRequestMatcher.withDefaults().matcher(p)).toList());
    }

    static RequestMatcher post(String pattern) {
        return PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, pattern);
    }
}
