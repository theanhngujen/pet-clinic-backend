package vn.phsms.identity.internal;

import java.io.IOException;
import java.util.Collection;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.web.AuthenticationEntryPoint;

import vn.phsms.shared.web.Problems;

/**
 * 401 problem for a missing or rejected access token (SDS 04 FI-03). A genuine token whose only defects are
 * expiry or an ended session gives {@code SESSION_REVOKED} (sign in again) or {@code TOKEN_EXPIRED} (refresh);
 * anything else is {@code TOKEN_INVALID}, so the frontend never refreshes on a forged token.
 */
final class ProblemAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final Set<String> GENUINE_TOKEN_ERRORS = Set.of(TokenValidators.EXPIRED, TokenValidators.SESSION_REVOKED);

    private final Problems problems;

    ProblemAuthenticationEntryPoint(Problems problems) {
        this.problems = problems;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
            throws IOException {
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        problems.write(request, response, 401, code(e));
    }

    static String code(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof JwtValidationException invalid) {
                Collection<OAuth2Error> errors = invalid.getErrors();
                if (errors.isEmpty() || errors.stream().anyMatch(err -> !GENUINE_TOKEN_ERRORS.contains(err.getErrorCode()))) {
                    return "TOKEN_INVALID";
                }
                return errors.stream().anyMatch(err -> TokenValidators.SESSION_REVOKED.equals(err.getErrorCode()))
                        ? "SESSION_REVOKED" : "TOKEN_EXPIRED";
            }
        }
        return "TOKEN_INVALID";
    }
}
