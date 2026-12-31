package vn.phsms.shared;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.http.HttpMethod;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** Whoever runs the API asks on the management port whether it is up, and has no access token. */
class AnswerHealthChecksTest extends ApiTest {

    private static final String HEALTH = "/actuator/health";
    private static final String LIVENESS = HEALTH + "/liveness";
    private static final String READINESS = HEALTH + "/readiness";

    private final RestTestClient managementApi;

    AnswerHealthChecksTest(@LocalManagementPort int port) {
        this.managementApi = RestTestClient.bindToServer()
                .baseUrl("http://localhost:" + port)
                .build();
    }

    @ParameterizedTest
    @ValueSource(strings = {LIVENESS, READINESS})
    void health_check_without_access_token_answers_the_status_only(String healthCheck) {
        // given
        var anonymous = managementApi;

        // when
        var response = anonymous.get().uri(healthCheck).exchange();

        // then
        response.expectStatus().isOk().expectBody().json("{\"status\": \"UP\"}", JsonCompareMode.STRICT);
    }

    @ParameterizedTest
    @CsvSource({
        "GET, /actuator",
        "GET, " + HEALTH,
        "GET, " + LIVENESS + "/livenessState",
        "GET, " + READINESS + "/readinessState",
        "POST, " + LIVENESS,
        "POST, " + READINESS,
        "GET, " + UNKNOWN_ROUTE
    })
    void any_other_request_to_the_management_port_needs_an_access_token(String method, String path) {
        // given
        var anonymous = managementApi;

        // when
        var response = anonymous.method(HttpMethod.valueOf(method)).uri(path).exchange();

        // then
        expectRefused(response, 401, "unauthenticated");
    }

    @ParameterizedTest
    @ValueSource(strings = {HEALTH, LIVENESS, READINESS})
    void health_checks_are_not_open_on_the_port_of_the_api(String path) {
        // given
        var anonymous = api;

        // when
        var response = anonymous.get().uri(path).exchange();

        // then
        expectRefused(response, 401, "unauthenticated");
    }
}
