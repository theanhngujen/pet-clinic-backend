package vn.phsms.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.support.Fixtures.freshPhone;
import static vn.phsms.support.Fixtures.registration;

import java.util.Map;
import java.util.UUID;
import java.util.stream.StreamSupport;

import org.junit.jupiter.api.Test;

import vn.phsms.support.ApiIT;

/** Cross-cutting HTTP conventions (SDS 04 §1–3), exercised on the registration operations. */
class ApiConventionsIT extends ApiIT {

    private static final String CONFIRM = "/auth/verifications/%s/confirm";

    @Test
    void tc_api_010_invalidBodyGivesValidationProblemWithPointers() {
        var missing = api.post("/auth/register", "{\"phone\":\"+84901234567\"}").conformsTo("register");
        assertThat(missing.status()).isEqualTo(400);
        assertThat(missing.json().get("code").asText()).isEqualTo("VALIDATION_FAILED");
        var fields = StreamSupport.stream(missing.json().get("errors").spliterator(), false)
                .map(e -> e.get("field").asText()).toList();
        assertThat(fields).contains("/displayName", "/password", "/privacyNoticeVersion");
        assertThat(missing.body()).doesNotContainIgnoringCase("exception").doesNotContainIgnoringCase("select ");

        var wrongEnum = api.post("/auth/register", registration(freshPhone()).replace("}", ",\"locale\":\"fr-FR\"}"));
        assertThat(wrongEnum.conformsTo("register").status()).isEqualTo(400);

        var unknownField = api.post("/auth/register", registration(freshPhone()).replace("}", ",\"isAdmin\":true}"));
        assertThat(unknownField.conformsTo("register").status()).isEqualTo(400);
        assertThat(unknownField.json().get("code").asText()).isEqualTo("VALIDATION_FAILED");
    }

    @Test
    void tc_api_014_requestIdIsEchoedOrGenerated() {
        var echoed = api.send("POST", "/auth/register", "{}", Map.of("X-Request-Id", "abc"));
        assertThat(echoed.header("X-Request-Id")).isEqualTo("abc");
        assertThat(echoed.json().get("requestId").asText()).isEqualTo("abc");
        assertThat(echoed.json().get("instance").asText()).endsWith(":abc");

        var generated = api.post("/auth/register", "{}");
        assertThat(generated.header("X-Request-Id")).isNotBlank();
        assertThat(generated.json().get("requestId").asText()).isEqualTo(generated.header("X-Request-Id"));
    }

    @Test
    void tc_api_018_problemTextIsLocalizedAndCodeIsStable() {
        var vi = api.post("/auth/register", "{}");
        var en = api.send("POST", "/auth/register", "{}", Map.of("Accept-Language", "en"));
        var viExplicit = api.send("POST", "/auth/register", "{}", Map.of("Accept-Language", "vi"));

        assertThat(vi.json().get("title").asText()).isEqualTo("Dữ liệu không hợp lệ");
        assertThat(viExplicit.json().get("title").asText()).isEqualTo("Dữ liệu không hợp lệ");
        assertThat(en.json().get("title").asText()).isEqualTo("Invalid input");
        assertThat(en.json().get("code").asText()).isEqualTo(vi.json().get("code").asText()).isEqualTo("VALIDATION_FAILED");
    }

    @Test
    void tc_api_021_undefinedMethodGives405Problem() {
        var delete = api.send("DELETE", "/auth/register", null, Map.of()).isProblem();
        var put = api.send("PUT", "/auth/register", "{}", Map.of()).isProblem();
        assertThat(delete.status()).isEqualTo(405);
        assertThat(put.status()).isEqualTo(405);
        assertThat(delete.json().get("code").asText()).isEqualTo("METHOD_NOT_ALLOWED");
    }

    @Test
    void tc_api_022_idsAreUuidV7() {
        var response = api.post("/auth/register", registration(freshPhone()));
        UUID id = UUID.fromString(response.json().get("challengeId").asText());
        assertThat(id.version()).isEqualTo(7);
    }

    @Test
    void tc_api_050_malformedOrWrongVersionPathIdIs400() {
        String body = "{\"code\":\"123456\"}";
        var malformed = api.post(CONFIRM.formatted("abc"), body).conformsTo("confirmVerification");
        var version4 = api.post(CONFIRM.formatted(UUID.randomUUID()), body).conformsTo("confirmVerification");
        assertThat(malformed.status()).isEqualTo(400);
        assertThat(malformed.json().get("code").asText()).isEqualTo("VALIDATION_FAILED");
        assertThat(version4.status()).isEqualTo(400);

        // The contract has no 404 here: an unknown challenge is indistinguishable from a wrong code.
        var unknown = api.post(CONFIRM.formatted("0193a1b2-c3d4-7e5f-8a6b-7c8d9e0f1a2b"), body)
                .conformsTo("confirmVerification");
        assertThat(unknown.status()).isEqualTo(422);
        assertThat(unknown.json().get("code").asText()).isEqualTo("OTP_INVALID");
    }

    @Test
    void tc_api_059_oversizeMalformedAndWrongMediaTypeAreProblems() {
        String big = registration(freshPhone()).replace("\"An\"", "\"An\"").replace("Nguyễn Thị Hồng", "x".repeat(1_100_000));
        var tooLarge = api.post("/auth/register", big).isProblem();
        assertThat(tooLarge.status()).isEqualTo(413);
        assertThat(tooLarge.json().get("code").asText()).isEqualTo("PAYLOAD_TOO_LARGE");

        var malformed = api.post("/auth/register", "{\"displayName\":").conformsTo("register");
        assertThat(malformed.status()).isEqualTo(400);

        var wrongType = api.send("POST", "/auth/register", "displayName=An", Map.of("Content-Type", "text/plain")).isProblem();
        assertThat(wrongType.status()).isEqualTo(415);
        assertThat(wrongType.json().get("code").asText()).isEqualTo("UNSUPPORTED_MEDIA_TYPE");
    }
}
