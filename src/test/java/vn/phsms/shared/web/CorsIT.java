package vn.phsms.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.support.Fixtures.freshPhone;
import static vn.phsms.support.Fixtures.login;

import java.util.Arrays;
import java.util.Map;

import org.junit.jupiter.api.Test;

import vn.phsms.support.Api;
import vn.phsms.support.ApiIT;

/** CORS for the browser frontend (SDS 04 §8, OD-03 same-site subdomains). */
class CorsIT extends ApiIT {

    private Api.Response preflight(String path, String origin, String method) {
        return api.send("OPTIONS", path, null, Map.of(
                "Origin", origin,
                "Access-Control-Request-Method", method,
                "Access-Control-Request-Headers", "authorization, content-type, idempotency-key, if-match, x-phsms-csrf"));
    }

    private static java.util.List<String> list(String header) {
        return header == null ? java.util.List.of()
                : Arrays.stream(header.split(",")).map(String::trim).map(String::toUpperCase).toList();
    }

    @Test
    void tc_api_030_preflightFromTheFrontendIsAllowedWithCredentials() {
        var response = preflight("/appointments", FRONTEND_ORIGIN, "POST");

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.header("Access-Control-Allow-Origin")).isEqualTo(FRONTEND_ORIGIN);
        assertThat(response.header("Access-Control-Allow-Credentials")).isEqualTo("true");
        assertThat(list(response.header("Access-Control-Allow-Methods")))
                .containsExactlyInAnyOrder("GET", "POST", "PATCH", "PUT", "OPTIONS");
        assertThat(list(response.header("Access-Control-Allow-Headers")))
                .contains("IDEMPOTENCY-KEY", "IF-MATCH", "X-PHSMS-CSRF");
        assertThat(response.header("Access-Control-Max-Age")).isEqualTo("600");
    }

    @Test
    void tc_api_030_responsesExposeTheConventionHeaders() {
        var response = api.send("POST", "/auth/login", login(freshPhone(), "x"), Map.of("Origin", FRONTEND_ORIGIN));

        assertThat(response.header("Access-Control-Allow-Origin")).isEqualTo(FRONTEND_ORIGIN);
        assertThat(list(response.header("Access-Control-Expose-Headers")))
                .contains("ETAG", "LOCATION", "RETRY-AFTER", "X-REQUEST-ID", "RATELIMIT-LIMIT");
    }

    @Test
    void tc_api_031_preflightFromAnUnknownOriginGetsNoCorsHeaders() {
        for (String origin : new String[] {"https://evil.example", "null", FRONTEND_ORIGIN + ".evil.example"}) {
            var response = preflight("/auth/refresh", origin, "POST");
            assertThat(response.header("Access-Control-Allow-Origin")).as(origin).isNull();
            assertThat(response.header("Access-Control-Allow-Credentials")).as(origin).isNull();
        }
    }

    @Test
    void tc_api_033_deleteIsNotAllowed() {
        var response = preflight("/appointments", FRONTEND_ORIGIN, "DELETE");

        assertThat(list(response.header("Access-Control-Allow-Methods"))).doesNotContain("DELETE");
        assertThat(response.header("Access-Control-Allow-Origin")).isNull();
    }

    @Test
    void tc_api_032_webhooksAnswerNoBrowserOrigin() {
        var response = preflight("/webhooks/payments/demo/key", FRONTEND_ORIGIN, "POST");

        assertThat(response.header("Access-Control-Allow-Origin")).isNull();
    }
}
