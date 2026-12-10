package vn.phsms.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.support.Fixtures.PASSWORD;
import static vn.phsms.support.Fixtures.login;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import vn.phsms.support.Api;
import vn.phsms.support.ApiIT;

/** FR-AUTH-007 sessions: refresh rotation, reuse detection, idle expiry, logout (SDS 06 §2.2–3). */
@Tag("FR-AUTH-007")
class SessionIT extends ApiIT {

    static final String COOKIE = "__Secure-phsms_rt";

    private Instant start;

    private Api.Response signIn() {
        start = start == null ? clock.instant() : start;
        return api.post("/auth/login", login(activeAccount(), PASSWORD));
    }

    @AfterEach
    void rewindClock() {
        // Long jumps would push later tests' audit rows past the partitions created ahead.
        if (start != null) {
            clock.set(start);
        }
    }

    /** A browser call from the frontend: cookie, CSRF header and allowed Origin, unless overridden. */
    private Api.Response cookieCall(String path, String refreshToken, Map<String, String> overrides) {
        Map<String, String> headers = new LinkedHashMap<>();
        if (refreshToken != null) {
            headers.put("Cookie", COOKIE + "=" + refreshToken);
        }
        headers.put("X-PHSMS-CSRF", "1");
        headers.put("Origin", FRONTEND_ORIGIN);
        headers.putAll(overrides);
        return api.send("POST", path, null, headers);
    }

    private Api.Response refresh(String refreshToken) {
        return cookieCall("/auth/refresh", refreshToken, Map.of());
    }

    private static void assertUnauthenticated(Api.Response response, String code) {
        assertThat(response.status()).isEqualTo(401);
        assertThat(response.json().get("code").asText()).isEqualTo(code);
        // A dead cookie is cleared so the browser stops sending it.
        assertThat(response.setCookie(COOKIE)).contains("Max-Age=0");
    }

    @Test
    void tc_api_042_refreshIssuesNewAccessTokenAndRotatesTheCookie() {
        var signedIn = signIn();
        String r1 = signedIn.cookieValue(COOKIE);
        clock.advance(Duration.ofMinutes(5));

        var refreshed = refresh(r1).conformsTo("refreshToken");

        assertThat(refreshed.status()).isEqualTo(200);
        String r2 = refreshed.cookieValue(COOKIE);
        assertThat(r2).isNotBlank().isNotEqualTo(r1);
        assertThat(refreshed.setCookie(COOKIE)).contains("HttpOnly", "Secure", "SameSite=Strict", "Path=/api/v1/auth");
        String access = refreshed.json().get("accessToken").asText();
        assertThat(access).isNotEqualTo(signedIn.json().get("accessToken").asText());
        assertThat(api.send("GET", "/me/contexts", null, Map.of("Authorization", "Bearer " + access)).status())
                .isNotIn(401, 403);
        assertThat(refresh(r2).status()).isEqualTo(200);
    }

    @Test
    void tc_api_044_refreshWithoutCookieIsUnauthenticated() {
        var response = refresh(null).conformsTo("refreshToken");
        assertThat(response.status()).isEqualTo(401);
        assertThat(response.json().get("code").asText()).isEqualTo("TOKEN_INVALID");

        assertThat(refresh("not-a-token").status()).isEqualTo(401);
    }

    @Test
    @Tag("NFR-SEC-12")
    void tc_sec_056_reusingARotatedTokenRevokesTheWholeFamily() {
        String r1 = signIn().cookieValue(COOKIE);
        String r2 = refresh(r1).cookieValue(COOKIE);

        assertUnauthenticated(refresh(r1).conformsTo("refreshToken"), "SESSION_REVOKED");
        assertUnauthenticated(refresh(r2), "SESSION_REVOKED");
    }

    @Test
    @Tag("NFR-SEC-12")
    void tc_sec_057_ownerSessionExpiresAfterThirtyIdleDays() {
        String r1 = signIn().cookieValue(COOKIE);
        clock.advance(Duration.ofDays(30).minusMinutes(1));
        var stillAlive = refresh(r1);
        assertThat(stillAlive.status()).isEqualTo(200);

        // Each refresh restarts the idle period.
        clock.advance(Duration.ofDays(30).plusMinutes(1));
        assertUnauthenticated(refresh(stillAlive.cookieValue(COOKIE)), "SESSION_REVOKED");
    }

    @Test
    void tc_api_043_refreshWithoutCsrfHeaderIsForbiddenAndDoesNotRotate() {
        String r1 = signIn().cookieValue(COOKIE);
        Map<String, String> noCsrf = new LinkedHashMap<>();
        noCsrf.put("X-PHSMS-CSRF", null);

        var forbidden = cookieCall("/auth/refresh", r1, noCsrf).conformsTo("refreshToken");
        var wrongValue = cookieCall("/auth/refresh", r1, Map.of("X-PHSMS-CSRF", "yes"));

        assertForbidden(forbidden);
        assertForbidden(wrongValue);
        assertThat(refresh(r1).status()).as("cookie was not rotated").isEqualTo(200);
    }

    @Test
    @Tag("TC-SEC-087")
    void tc_sec_087_refreshWithoutOrWithForeignOriginIsForbiddenAndDoesNotRotate() {
        String r1 = signIn().cookieValue(COOKIE);
        Map<String, String> noOrigin = new LinkedHashMap<>();
        noOrigin.put("Origin", null);

        assertForbidden(cookieCall("/auth/refresh", r1, noOrigin).conformsTo("refreshToken"));
        assertForbidden(cookieCall("/auth/refresh", r1, Map.of("Origin", "https://evil.example")));
        assertForbidden(cookieCall("/auth/refresh", r1, Map.of("Origin", "null")));
        assertForbidden(cookieCall("/auth/logout", r1, noOrigin).conformsTo("logout"));
        assertThat(refresh(r1).status()).as("cookie was not rotated or revoked").isEqualTo(200);
    }

    @Test
    void tc_api_048_logoutRevokesTheSessionAndClearsTheCookie() throws Exception {
        String r1 = signIn().cookieValue(COOKIE);

        var loggedOut = cookieCall("/auth/logout", r1, Map.of()).conformsTo("logout");

        assertThat(loggedOut.status()).isEqualTo(204);
        assertThat(loggedOut.setCookie(COOKIE)).contains("Max-Age=0", "Path=/api/v1/auth");
        assertUnauthenticated(refresh(r1).conformsTo("refreshToken"), "SESSION_REVOKED");
        // Logging out twice, or without a cookie, still succeeds and clears the cookie.
        assertThat(cookieCall("/auth/logout", r1, Map.of()).status()).isEqualTo(204);
        assertThat(cookieCall("/auth/logout", null, Map.of()).status()).isEqualTo(204);
    }

    @Test
    void at_fr_auth_007_ac1_accessTokenOfARevokedSessionIsRejected() throws Exception {
        var signedIn = signIn();
        String access = signedIn.json().get("accessToken").asText();
        Map<String, String> bearer = Map.of("Authorization", "Bearer " + access);
        assertThat(api.send("GET", "/me/contexts", null, bearer).status()).isNotIn(401, 403);

        cookieCall("/auth/logout", signedIn.cookieValue(COOKIE), Map.of());

        var rejected = api.send("GET", "/me/contexts", null, bearer).conformsTo("listMyContexts");
        assertThat(rejected.status()).isEqualTo(401);
        assertThat(rejected.json().get("code").asText()).isEqualTo("SESSION_REVOKED");
        String userId = com.nimbusds.jwt.SignedJWT.parse(access).getJWTClaimsSet().getSubject();
        assertThat(SignInIT.auditActions(userId)).contains("LOGOUT");
    }

    private static void assertForbidden(Api.Response response) {
        response.isProblem();
        assertThat(response.status()).isEqualTo(403);
        assertThat(response.json().get("code").asText()).isEqualTo("FORBIDDEN");
        assertThat(response.setCookie(COOKIE)).isNull();
    }

    @Test
    void refreshIgnoresAStaleAccessTokenOnTheRequest() {
        var signedIn = signIn();
        String expired = signedIn.json().get("accessToken").asText();
        clock.advance(Duration.ofMinutes(6));

        var refreshed = cookieCall("/auth/refresh", signedIn.cookieValue(COOKIE),
                Map.of("Authorization", "Bearer " + expired));

        assertThat(refreshed.status()).isEqualTo(200);
    }
}
