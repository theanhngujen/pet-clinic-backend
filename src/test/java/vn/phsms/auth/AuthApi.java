package vn.phsms.auth;

import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/** Requests to the auth endpoints that several tests share, and what they answer. */
final class AuthApi {

    static final String REFRESH_TOKEN_COOKIE = "phsms_refresh_token";
    /** The path the refresh token cookie is limited to. */
    static final String STAFF_AUTH = "/api/v1/auth/staff";

    static final String STAFF_REFRESH = STAFF_AUTH + "/refresh";
    static final String CUSTOMER_REFRESH = "/api/v1/auth/customers/refresh";
    static final String STAFF_SIGN_OUT = STAFF_AUTH + "/sign-out";
    static final String CUSTOMER_SIGN_OUT = "/api/v1/auth/customers/sign-out";

    private AuthApi() {}

    /** Refreshes as the staff web app does: the browser sends the cookie. */
    static ResponseSpec requestStaffRefresh(RestTestClient client, String refreshToken) {
        return client.post()
                .uri(STAFF_REFRESH)
                .cookie(REFRESH_TOKEN_COOKIE, refreshToken)
                .exchange();
    }

    /** Refreshes as the mobile app does. */
    static ResponseSpec requestCustomerRefresh(RestTestClient client, String refreshToken) {
        return client.post()
                .uri(CUSTOMER_REFRESH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("refreshToken", refreshToken))
                .exchange();
    }

    /** Signs out as the staff web app does: the browser sends the cookie. */
    static ResponseSpec requestStaffSignOut(RestTestClient client, String refreshToken) {
        return client.post()
                .uri(STAFF_SIGN_OUT)
                .cookie(REFRESH_TOKEN_COOKIE, refreshToken)
                .exchange();
    }

    /** Signs out as the mobile app does. */
    static ResponseSpec requestCustomerSignOut(RestTestClient client, String refreshToken) {
        return client.post()
                .uri(CUSTOMER_SIGN_OUT)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("refreshToken", refreshToken))
                .exchange();
    }

    /** The tokens of a successful staff sign-in or refresh, failing the test if it was refused. */
    static Tokens staffTokensIn(ResponseSpec response) {
        var result = response.expectStatus().isOk().returnResult(Tokens.class);
        var cookie = result.getResponseCookies().getFirst(REFRESH_TOKEN_COOKIE);
        if (cookie == null) {
            throw new AssertionError("The response sets no refresh token cookie");
        }
        return new Tokens(result.getResponseBody().accessToken(), cookie.getValue());
    }

    /** The tokens of a successful Customer sign-in or refresh, failing the test if it was refused. */
    static Tokens customerTokensIn(ResponseSpec response) {
        return response.expectStatus().isOk().returnResult(Tokens.class).getResponseBody();
    }

    /** The refresh token a Customer refresh handed out, or an empty text when it was refused. */
    static String refreshTokenOrNone(ResponseSpec response) {
        var result = response.returnResult(Tokens.class);
        if (!result.getStatus().is2xxSuccessful()) {
            return "";
        }
        return result.getResponseBody().refreshToken();
    }

    /** An access token and the refresh token handed out with it. */
    record Tokens(String accessToken, String refreshToken) {}
}
