package vn.phsms.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import vn.phsms.support.ApiTest;
import vn.phsms.support.ProbeController;

@ExtendWith(OutputCaptureExtension.class)
class KeepDatabaseValuesOutOfLogsTest extends ApiTest {

    @Test
    void unexpected_constraint_violation_is_logged_by_constraint_name_without_the_values(CapturedOutput output) {
        // given
        var phoneNumber = uniquePhoneNumber();

        // when
        var response = asFirstAdmin()
                .post()
                .uri(ProbeController.DATABASE_FAILURE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("phoneNumber", phoneNumber))
                .exchange();

        // then
        response.expectStatus().isEqualTo(500).expectBody().jsonPath("$.code").isEqualTo("internal-error");
        assertThat(output.getAll())
                .contains(ProbeController.DATABASE_FAILURE_CONSTRAINT)
                .doesNotContain(phoneNumber);
    }
}
