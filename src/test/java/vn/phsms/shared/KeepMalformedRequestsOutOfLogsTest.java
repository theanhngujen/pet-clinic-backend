package vn.phsms.shared;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.auth.AuthApi.REFRESH_TOKEN_COOKIE;
import static vn.phsms.auth.AuthApi.STAFF_REFRESH;
import static vn.phsms.customers.CustomersApi.CUSTOMERS;
import static vn.phsms.customers.MicrochipsApi.PETS;
import static vn.phsms.customers.MicrochipsApi.uniqueMicrochipNumber;

import java.io.IOException;
import java.net.Socket;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import vn.phsms.support.ApiTest;

/**
 * Tomcat quotes what it cannot read of a request. The log levels in {@code application.yaml} keep a URL, a header and a
 * cookie out of the log, and {@code ProblemDetailsAdvice} a parameter.
 */
@ExtendWith(OutputCaptureExtension.class)
class KeepMalformedRequestsOutOfLogsTest extends ApiTest {

    private final int port;

    KeepMalformedRequestsOutOfLogsTest(@LocalServerPort int port) {
        this.port = port;
    }

    @Test
    void phone_number_in_a_url_with_a_forbidden_character_is_never_logged(CapturedOutput output) throws Exception {
        // given
        var digits = uniquePhoneNumber().substring(1);

        // when
        var answer = answerTo("GET " + CUSTOMERS + "?phoneNumber=%2B" + digits + "{");

        // then
        assertThat(answer).startsWith("HTTP/1.1 400");
        assertThat(output.getAll()).doesNotContain(digits);
    }

    @ParameterizedTest
    @ValueSource(strings = {"%zz", "%ff"})
    void search_for_a_value_that_cannot_be_decoded_is_refused_and_never_logged(
            String undecodable, CapturedOutput output) throws Exception {
        // given
        var digits = uniquePhoneNumber().substring(1);
        var microchipNumber = uniqueMicrochipNumber();
        var staffMember = createStaffMember("CUSTOMER_SERVICE_STAFF");
        var authorization = "Authorization: Bearer " + signIn(staffMember.username(), staffMember.password());

        // when
        var customers = answerTo("GET " + CUSTOMERS + "?phoneNumber=%2B" + digits + undecodable, authorization);
        var pets = answerTo("GET " + PETS + "?microchipNumber=" + microchipNumber + undecodable, authorization);

        // then
        assertThat(customers).startsWith("HTTP/1.1 400").contains("\"code\":\"invalid-request\"");
        assertThat(pets).startsWith("HTTP/1.1 400").contains("\"code\":\"invalid-request\"");
        assertThat(output.getAll()).doesNotContain(digits).doesNotContain(microchipNumber);
    }

    @Test
    void access_token_in_a_malformed_header_is_never_logged(CapturedOutput output) throws Exception {
        // given
        var accessToken = "access-token-" + UUID.randomUUID();
        var headerWithSpaceBeforeColon = "Authorization : Bearer " + accessToken;

        // when
        var answer = answerTo("GET " + CUSTOMERS, headerWithSpaceBeforeColon);

        // then
        assertThat(answer).startsWith("HTTP/1.1 400");
        assertThat(output.getAll()).doesNotContain(accessToken);
    }

    @Test
    void refresh_token_in_a_malformed_cookie_is_never_logged(CapturedOutput output) throws Exception {
        // given
        var refreshToken = "refresh-token-" + UUID.randomUUID();
        var cookieWithSpaceInValue = "Cookie: " + REFRESH_TOKEN_COOKIE + "=" + refreshToken + " x";

        // when
        var answer = answerTo("POST " + STAFF_REFRESH, cookieWithSpaceInValue);

        // then
        assertThat(answer).startsWith("HTTP/1.1 401");
        assertThat(output.getAll()).doesNotContain(refreshToken);
    }

    /** Sends a request as it is written here, which HTTP clients would correct or refuse, and returns the answer. */
    private String answerTo(String methodAndUrl, String... headers) throws IOException {
        var request = methodAndUrl + " HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\nContent-Length: 0\r\n"
                + String.join("\r\n", headers) + (headers.length == 0 ? "" : "\r\n") + "\r\n";
        try (var socket = new Socket("localhost", port)) {
            socket.setSoTimeout(10_000);
            socket.getOutputStream().write(request.getBytes(UTF_8));
            return new String(socket.getInputStream().readAllBytes(), UTF_8);
        }
    }
}
