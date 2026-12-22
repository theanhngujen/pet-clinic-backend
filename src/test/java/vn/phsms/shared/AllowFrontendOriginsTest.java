package vn.phsms.shared;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import vn.phsms.support.ApiTest;

class AllowFrontendOriginsTest extends ApiTest {

    /** A path that needs a token: a preflight carries none, so it has to be answered before authentication. */
    private static final String PROTECTED_PATH = UNKNOWN_ROUTE;

    @ParameterizedTest
    @ValueSource(strings = {"GET", "POST", "PUT", "DELETE"})
    void preflight_from_an_allowed_origin_is_accepted(String method) {
        // when
        var response = api.options()
                .uri(PROTECTED_PATH)
                .header(HttpHeaders.ORIGIN, FRONTEND_ORIGIN)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type,x-correlation-id")
                .exchange();

        // then
        response.expectStatus()
                .isOk()
                .expectHeader()
                .valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND_ORIGIN);
    }

    @Test
    void response_to_an_allowed_origin_shows_its_correlation_id() {
        // when
        var response = api.get()
                .uri("/v3/api-docs")
                .header(HttpHeaders.ORIGIN, FRONTEND_ORIGIN)
                .exchange();

        // then
        response.expectStatus()
                .isOk()
                .expectHeader()
                .valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND_ORIGIN)
                .expectHeader()
                .valueEquals(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, "X-Correlation-Id");
    }

    @Test
    void preflight_from_another_origin_is_refused() {
        // when
        var response = api.options()
                .uri(PROTECTED_PATH)
                .header(HttpHeaders.ORIGIN, "http://elsewhere.test")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .exchange();

        // then
        response.expectStatus().isForbidden().expectHeader().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
    }
}
