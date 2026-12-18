package vn.phsms.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import vn.phsms.support.ApiTest;
import vn.phsms.support.ProbeController;

class ReportErrorsWithCodesTest extends ApiTest {

    @Test
    void unknown_route_returns_problem_details_with_not_found_code() {
        // given
        var unknownRoute = "/api/v1/no-such-resource";

        // when
        var response = asFirstAdmin().get().uri(unknownRoute).exchange();

        // then
        response.expectStatus()
                .isNotFound()
                .expectHeader()
                .contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.status")
                .isEqualTo(404)
                .jsonPath("$.title")
                .isEqualTo("Not Found")
                .jsonPath("$.code")
                .isEqualTo("not-found")
                .jsonPath("$.instance")
                .isEqualTo(unknownRoute);
    }

    @Test
    void invalid_request_returns_problem_details_with_validation_failed_code_and_field_errors() {
        // given
        var requestWithBlankName = Map.of("name", " ");

        // when
        var response = asFirstAdmin()
                .post()
                .uri(ProbeController.PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestWithBlankName)
                .exchange();

        // then
        response.expectStatus()
                .isBadRequest()
                .expectHeader()
                .contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.status")
                .isEqualTo(400)
                .jsonPath("$.code")
                .isEqualTo("validation-failed")
                .jsonPath("$.errors.length()")
                .isEqualTo(1)
                .jsonPath("$.errors[0].field")
                .isEqualTo("name")
                .jsonPath("$.errors[0].message")
                .isNotEmpty();
    }

    @Test
    void broken_domain_rule_returns_problem_details_with_its_code_and_status() {
        // given
        var ruleBrokenByThisRequest = "slot-full";

        // when
        var response = asFirstAdmin()
                .post()
                .uri(ProbeController.DOMAIN_RULE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("code", ruleBrokenByThisRequest))
                .exchange();

        // then
        response.expectStatus()
                .isEqualTo(409)
                .expectHeader()
                .contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.status")
                .isEqualTo(409)
                .jsonPath("$.title")
                .isEqualTo("Conflict")
                .jsonPath("$.code")
                .isEqualTo("slot-full")
                .jsonPath("$.detail")
                .isEqualTo("The rule slot-full was broken");
    }

    @Test
    void unexpected_error_returns_internal_error_code_without_its_message() {
        // given
        var failingEndpoint = ProbeController.FAILURE_PATH;

        // when
        var response = asFirstAdmin().post().uri(failingEndpoint).exchange();

        // then
        response.expectStatus()
                .isEqualTo(500)
                .expectHeader()
                .contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("internal-error")
                .jsonPath("$.detail")
                .isEqualTo("An unexpected error occurred")
                .consumeWith(result -> assertThat(new String(result.getResponseBodyContent(), StandardCharsets.UTF_8))
                        .doesNotContain(ProbeController.FAILURE_MESSAGE));
    }

    @Test
    void malformed_json_returns_problem_details_with_malformed_request_code() {
        // given
        var malformedJson = "{\"name\":";

        // when
        var response = asFirstAdmin()
                .post()
                .uri(ProbeController.PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(malformedJson)
                .exchange();

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("malformed-request");
    }

    @Test
    void request_rejected_before_reaching_the_api_still_returns_problem_details_with_a_code() {
        // given
        var pathTheFirewallRejects = "/api/v1/staff/me;jsessionid=abc";

        // when
        var response = api.get().uri(pathTheFirewallRejects).exchange();

        // then
        response.expectStatus()
                .isBadRequest()
                .expectHeader()
                .contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.status")
                .isEqualTo(400)
                .jsonPath("$.code")
                .isEqualTo("invalid-request")
                .jsonPath("$.timestamp")
                .isNotEmpty();
    }
}
