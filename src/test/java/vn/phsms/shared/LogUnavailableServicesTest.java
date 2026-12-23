package vn.phsms.shared;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import vn.phsms.support.ApiTest;
import vn.phsms.support.ProbeController;

@ExtendWith(OutputCaptureExtension.class)
class LogUnavailableServicesTest extends ApiTest {

    @Test
    void cause_of_an_unavailable_service_is_logged_but_not_shown_to_the_client(CapturedOutput output) {
        // given
        var endpoint = ProbeController.UNAVAILABLE_SERVICE_PATH;

        // when
        var response = asFirstAdmin().post().uri(endpoint).exchange();

        // then
        expectRefused(response, 503, "probe-unavailable");
        assertThat(output.getAll()).contains("probe-unavailable").contains(ProbeController.FAILURE_MESSAGE);
    }
}
