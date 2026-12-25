package vn.phsms.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.auth.AuthApi.STAFF_REFRESH;
import static vn.phsms.auth.AuthApi.STAFF_SIGN_OUT;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import tools.jackson.databind.json.JsonMapper;
import vn.phsms.support.ApiTest;

class ServeApiDocumentationTest extends ApiTest {

    /** Where the documentation is written, to read how a type is documented without starting the application. */
    private static final Path SERVED_DOCUMENTATION = Path.of("target", "api-docs.json");

    @Test
    void running_api_serves_its_openapi_documentation() throws IOException {
        // given
        var documentationPath = "/v3/api-docs";

        // when
        var response = api.get().uri(documentationPath).exchange();

        // then
        var documentation = response.expectStatus()
                .isOk()
                .expectHeader()
                .contentTypeCompatibleWith(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.openapi")
                .value(String.class, version -> assertThat(version).startsWith("3."))
                .jsonPath("$.info.title")
                .isEqualTo("PHSMS API")
                .returnResult()
                .getResponseBody();
        // It is served on one line, which cannot be searched.
        Files.writeString(
                SERVED_DOCUMENTATION,
                JsonMapper.shared().readTree(documentation).toPrettyString());
    }

    /** The format {@code date-time} would promise an offset, which requests are refused for and responses lack. */
    @ParameterizedTest
    @ValueSource(strings = {"BookAppointmentRequest", "AppointmentResponse", "TimeSlotResponse"})
    void date_with_a_time_is_documented_as_a_local_one_without_an_offset(String schema) {
        // given
        var startsAt = "$.components.schemas." + schema + ".properties.startsAt";

        // when
        var response = api.get().uri("/v3/api-docs").exchange();

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath(startsAt + ".type")
                .isEqualTo("string")
                .jsonPath(startsAt + ".format")
                .isEqualTo("date-time-local")
                .jsonPath(startsAt + ".example")
                .isEqualTo("2026-12-20T09:00");
    }

    /** The controller takes it as a servlet cookie, whose own fields would be documented otherwise. */
    @ParameterizedTest
    @ValueSource(strings = {STAFF_REFRESH, STAFF_SIGN_OUT})
    void refresh_token_cookie_of_the_web_app_is_documented_as_a_string(String path) {
        // given
        var cookie = "$.paths['" + path + "'].post.parameters[0]";

        // when
        var response = api.get().uri("/v3/api-docs").exchange();

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath(cookie + ".in")
                .isEqualTo("cookie")
                .jsonPath(cookie + ".name")
                .isEqualTo("phsms_refresh_token")
                .jsonPath(cookie + ".schema.type")
                .isEqualTo("string")
                .jsonPath(cookie + ".schema.properties")
                .doesNotExist();
    }
}
