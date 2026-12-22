package vn.phsms.shared;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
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
                {"number": 2, "flag": true, "text": "bring the vaccination book",
                 "date": "2026-06-02", "time": "08:30", "dateTime": "2026-06-02T08:30"}
                """);

        // then
        response.expectStatus().isOk().expectBody().json("""
                        {"number": 2, "flag": true, "text": "bring the vaccination book",
                         "date": "2026-06-02", "time": "08:30:00", "dateTime": "2026-06-02T08:30:00"}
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

    /** Read loosely, each of these would become a local date or time up to a day away from the one the client meant. */
    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"date\": \"2026-06-02T23:00:00Z\"}",
                "{\"date\": \"2026-06-02T23:00:00\"}",
                "{\"date\": \"2026-06-31\"}",
                "{\"date\": 20000}",
                "{\"date\": \"+12026-06-02\"}",
                "{\"time\": \"08:30Z\"}",
                "{\"dateTime\": \"2026-06-02T08:30:00Z\"}",
                "{\"dateTime\": \"2026-06-02T08:30:00+07:00\"}",
                "{\"dateTime\": \"2026-06-02\"}",
                "{\"dateTime\": \"+12026-06-02T08:30\"}"
            })
    void date_or_time_in_the_body_that_is_not_written_as_a_local_one_is_refused(String body) {
        // when
        var response = send("2026-06-02", body);

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("malformed-request");
    }

    @ParameterizedTest
    @ValueSource(strings = {"02/06/26", "02.06.26", "2026-6-2", "2026-06-31", "+12026-06-02", "-2026-06-02"})
    void date_that_is_not_a_real_date_written_as_year_month_day_is_refused(String date) {
        // when
        var response = send(date, "{}");

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("invalid-request");
    }

    /** Spring reads and writes XML as soon as a dependency brings an XML library, with none of the rules above. */
    @Test
    void body_in_xml_is_refused() {
        // when
        var response = asFirstAdmin()
                .post()
                .uri(ProbeController.TYPED_INPUT_PATH + "?date=2026-06-02")
                .contentType(MediaType.APPLICATION_XML)
                .body("<TypedInput><number>2</number></TypedInput>")
                .exchange();

        // then
        response.expectStatus()
                .isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("unsupported-media-type");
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
