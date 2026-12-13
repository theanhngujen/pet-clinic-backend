package vn.phsms.identity.internal.web;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

import vn.phsms.identity.internal.session.SessionRejectedException;
import vn.phsms.shared.web.Problems;

/**
 * 401 problem for a missing or rejected access token (SDS 04 FI-03). The session module says why a token was
 * rejected; a missing token is {@code TOKEN_INVALID}, so the frontend never refreshes without a token.
 */
final class ProblemAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final Problems problems;

    ProblemAuthenticationEntryPoint(Problems problems) {
        this.problems = problems;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
            throws IOException {
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        String code = e instanceof SessionRejectedException rejected ? SessionProblemCodes.of(rejected.reason())
                : "TOKEN_INVALID";
        problems.write(request, response, 401, code);
    }
}
