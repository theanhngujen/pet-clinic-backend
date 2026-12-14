package vn.phsms.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.support.Fixtures.PASSWORD;
import static vn.phsms.support.Fixtures.login;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.nimbusds.jwt.SignedJWT;

import vn.phsms.support.Api;
import vn.phsms.support.ApiIT;

/** FR-AUTH-007 the owner lists and ends their own sessions on any device (multi-device revocation, Q42, Q49). */
@Tag("FR-AUTH-007")
class MySessionsIT extends ApiIT {

    private static final String COOKIE = "__Secure-phsms_rt";

    private static String sessionId(Api.Response signedIn) throws Exception {
        return SignedJWT.parse(signedIn.json().get("accessToken").asText()).getJWTClaimsSet().getStringClaim("sid");
    }

    private Api.Response listSessions(Map<String, String> bearer) {
        return api.send("GET", "/me/sessions", null, bearer).conformsTo("listMySessions");
    }

    private Api.Response revoke(Map<String, String> bearer, String sessionId) {
        return api.send("POST", "/me/sessions/" + sessionId + "/revoke", null, bearer).conformsTo("revokeMySession");
    }

    @Test
    void listsTheActiveSessionsNewestFirstAndMarksTheCurrentOne() throws Exception {
        String phone = activeAccount();
        var laptop = api.send("POST", "/auth/login", login(phone, PASSWORD),
                Map.of("User-Agent", "Laptop browser"));
        clock.advance(java.time.Duration.ofSeconds(1));
        var phoneApp = api.send("POST", "/auth/login", login(phone, PASSWORD),
                Map.of("User-Agent", "Phone app"));

        var listed = listSessions(bearer(laptop));

        assertThat(listed.status()).isEqualTo(200);
        assertThat(listed.header("Cache-Control")).contains("no-store");
        JsonNode items = listed.json().get("items");
        assertThat(items).hasSize(2);
        assertThat(items.get(0).get("sessionId").asText()).isEqualTo(sessionId(phoneApp));
        assertThat(items.get(0).get("userAgent").asText()).isEqualTo("Phone app");
        assertThat(items.get(0).get("current").asBoolean()).isFalse();
        assertThat(items.get(1).get("sessionId").asText()).isEqualTo(sessionId(laptop));
        assertThat(items.get(1).get("current").asBoolean()).isTrue();
        assertThat(items.get(1).get("contextType").asText()).isEqualTo("OWNER");
        assertThat(listed.body()).doesNotContain(laptop.cookieValue(COOKIE), "ipHash", "198.18.");
    }

    @Test
    void endingAnotherDeviceSessionStopsItsAccessAndRefreshTokensAtOnce() throws Exception {
        String phone = activeAccount();
        var laptop = signIn(phone);
        var phoneApp = signIn(phone);

        var revoked = revoke(bearer(laptop), sessionId(phoneApp));

        assertThat(revoked.status()).isEqualTo(204);
        var call = api.send("GET", "/me/sessions", null, bearer(phoneApp));
        assertThat(call.status()).isEqualTo(401);
        assertThat(call.json().get("code").asText()).isEqualTo("SESSION_REVOKED");
        var refresh = api.send("POST", "/auth/refresh", null, Map.of("Cookie", COOKIE + "=" + phoneApp.cookieValue(COOKIE),
                "X-PHSMS-CSRF", "1", "Origin", FRONTEND_ORIGIN));
        assertThat(refresh.status()).isEqualTo(401);
        // The device that did it is unaffected; ending it again is a no-op.
        assertThat(listSessions(bearer(laptop)).json().get("items")).hasSize(1);
        assertThat(revoke(bearer(laptop), sessionId(phoneApp)).status()).isEqualTo(204);
        String userId = SignedJWT.parse(laptop.json().get("accessToken").asText()).getJWTClaimsSet().getSubject();
        assertThat(SignInIT.auditActions(userId)).containsOnlyOnce("SESSION_REVOKED");
    }

    @Test
    void theCurrentSessionCanEndItself() throws Exception {
        var signedIn = signIn(activeAccount());

        assertThat(revoke(bearer(signedIn), sessionId(signedIn)).status()).isEqualTo(204);

        assertThat(api.send("GET", "/me/sessions", null, bearer(signedIn)).status()).isEqualTo(401);
    }

    @Test
    @Tag("BR-SEC-001")
    void anotherUsersSessionIsNotFoundAndKeepsWorking() throws Exception {
        var mine = signIn(activeAccount());
        var theirs = signIn(activeAccount());

        var answer = revoke(bearer(mine), sessionId(theirs));
        var unknown = revoke(bearer(mine), UUID.randomUUID().toString());

        assertThat(answer.status()).isEqualTo(404);
        assertThat(answer.json().get("code").asText()).isEqualTo("NOT_FOUND");
        assertThat(unknown.status()).isEqualTo(404);
        assertThat(listSessions(bearer(theirs)).status()).isEqualTo(200);
    }

    @Test
    void withoutABearerTokenTheSessionsAreNotListed() {
        var answer = api.send("GET", "/me/sessions", null, Map.of()).conformsTo("listMySessions");

        assertThat(answer.status()).isEqualTo(401);
    }
}
