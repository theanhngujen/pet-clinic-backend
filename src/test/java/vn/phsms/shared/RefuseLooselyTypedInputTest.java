package vn.phsms.shared;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;
import vn.phsms.support.ProbeController;

/** Input of the wrong type is refused on every endpoint, never turned into a value the client did not send. */
class RefuseLooselyTypedInputTest extends ApiTest {

    @Test
    void input_of_the_right_types_is_accepted() {
        // when
        var response = send("2026-06-02", """
                {"number": 2, "flag": true, "text": "bring the vaccination book"}
                """);

        // then
        response.expectStatus().isOk().expectBody().json("""
                        {"number": 2, "flag": true, "text": "bring the vaccination book"}
                        """);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"number\": 2.9}",
                "{\"number\": -0.5}",
                "{\"number\": \"5\"}",
                "{\"number\": \"\"}",
                "{\"number\": true}",
                "{\"flag\": 1}",
                "{\"flag\": \"true\"}",
                "{\"text\": 12}",
                "{\"text\": true}",
                "{\"txt\": \"a misspelled field\"}"
            })
    void body_with_a_value_of_another_type_or_an_unknown_field_is_refused(String body) {
        // when
        var response = send("2026-06-02", body);

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("malformed-request");
    }

    @ParameterizedTest
    @ValueSource(strings = {"02/06/26", "02.06.26", "2026-6-2", "2026-06-31"})
    void date_that_is_not_a_real_date_written_as_year_month_day_is_refused(String date) {
        // when
        var response = send(date, "{}");

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("invalid-request");
    }

    private ResponseSpec send(String date, String body) {
        return asFirstAdmin()
                .post()
                .uri(ProbeController.TYPED_INPUT_PATH + "?date={date}", date)
                .header(HttpHeaders.ACCEPT_LANGUAGE, "vi-VN")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange();
    }
}
