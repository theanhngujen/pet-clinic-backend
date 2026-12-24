package vn.phsms.auth.controller;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.servlet.http.Cookie;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.auth.dto.AccessTokenResponse;
import vn.phsms.auth.dto.StaffSignInRequest;
import vn.phsms.auth.entity.RefreshToken;
import vn.phsms.auth.service.IssuedTokens;
import vn.phsms.auth.service.StaffSignIn;

/** The web app gets its refresh token only in a cookie, which no script on its pages can read (ADR 0006). */
@RestController
@RequestMapping(StaffSignInController.STAFF_AUTH)
class StaffSignInController {

    static final String STAFF_AUTH = "/api/v1/auth/staff";

    private static final String REFRESH_TOKEN_COOKIE = "phsms_refresh_token";

    private final StaffSignIn staffSignIn;

    StaffSignInController(StaffSignIn staffSignIn) {
        this.staffSignIn = staffSignIn;
    }

    @PostMapping("/sign-in")
    ResponseEntity<AccessTokenResponse> signIn(@Valid @RequestBody StaffSignInRequest request) {
        return toResponse(staffSignIn.signIn(request.username(), request.password()));
    }

    /** Keeps the staff member signed in: answers the next access token and replaces the cookie. */
    // Spring URL-decodes a cookie read as a String, and fails on one no browser of ours sends, such as "%zz".
    @PostMapping("/refresh")
    ResponseEntity<AccessTokenResponse> refresh(
            @Parameter(schema = @Schema(type = "string"))
                    @CookieValue(name = REFRESH_TOKEN_COOKIE, required = false)
                    @Nullable
                    Cookie refreshToken) {
        return toResponse(staffSignIn.refresh(refreshToken == null ? null : refreshToken.getValue()));
    }

    private static ResponseEntity<AccessTokenResponse> toResponse(IssuedTokens tokens) {
        var cookie = ResponseCookie.from(REFRESH_TOKEN_COOKIE, tokens.refreshToken())
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path(STAFF_AUTH)
                .maxAge(RefreshToken.LIFETIME)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(tokens.accessToken());
    }
}
