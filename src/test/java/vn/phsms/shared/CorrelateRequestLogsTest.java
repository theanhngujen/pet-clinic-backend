package vn.phsms.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.scheduling.SchedulingApi.TUESDAY_MORNING;
import static vn.phsms.scheduling.SchedulingApi.bookAtFrontDesk;
import static vn.phsms.scheduling.SchedulingApi.checkIn;
import static vn.phsms.scheduling.SchedulingApi.createBookableClinic;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.recordWeight;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.phsms.support.ApiTest;
import vn.phsms.support.ProbeController;

@ExtendWith(OutputCaptureExtension.class)
class CorrelateRequestLogsTest extends ApiTest {

    private static final String HEADER = "X-Correlation-Id";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void request_correlation_id_is_returned_and_appears_on_its_json_log_lines(CapturedOutput output) {
        // given
        var correlationId = "client-7f3a9c";

        // when
        var response = asFirstAdmin()
                .post()
                .uri(ProbeController.PATH)
                .header(HEADER, correlationId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", "Milo"))
                .exchange();

        // then
        response.expectStatus().isOk().expectHeader().valueEquals(HEADER, correlationId);
        assertThat(logLinesWithMessage(output, ProbeController.LOG_MESSAGE))
                .singleElement()
                .satisfies(line ->
                        assertThat(line.path("correlationId").asString()).isEqualTo(correlationId));
    }

    @Test
    void request_without_correlation_id_gets_a_generated_one_on_its_response_and_log_lines(CapturedOutput output) {
        // given
        var requestWithoutCorrelationId = Map.of("name", "Milo");

        // when
        var result = asFirstAdmin()
                .post()
                .uri(ProbeController.PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestWithoutCorrelationId)
                .exchange()
                .returnResult();

        // then
        var generated = result.getResponseHeaders().getFirst(HEADER);
        assertThat(generated).isNotBlank();
        assertThat(logLinesWithMessage(output, ProbeController.LOG_MESSAGE))
                .singleElement()
                .satisfies(line ->
                        assertThat(line.path("correlationId").asString()).isEqualTo(generated));
    }

    @Test
    void unsafe_correlation_id_is_replaced_by_a_generated_one() {
        // given
        var unsafeCorrelationId = "<script> value with spaces";

        // when
        var result = asFirstAdmin()
                .post()
                .uri(ProbeController.PATH)
                .header(HEADER, unsafeCorrelationId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", "Milo"))
                .exchange()
                .returnResult();

        // then
        assertThat(result.getResponseHeaders().getFirst(HEADER)).isNotBlank().isNotEqualTo(unsafeCorrelationId);
    }

    /** The Appointment is completed on another thread, after the response to the request that completed its Visit. */
    @Test
    void request_correlation_id_appears_on_the_log_lines_of_the_events_it_publishes(CapturedOutput output) {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 1, TUESDAY_MORNING);
        var staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        var petId = addPetOfCustomer(
                staffMember, createCustomer(staffMember, "Nguyễn Thị Hoa", uniquePhoneNumber()), dog("Vàng"));
        var appointmentId = bookAtFrontDesk(staffMember, clinicId, petId, grooming, "2026-06-02T08:00");
        var veterinarian = createStaffMember("VETERINARIAN", clinicId);
        var visitId = checkIn(staffMember, appointmentId, veterinarian.id());
        recordWeight(staffMember, visitId, 4.35);
        var correlationId = "client-" + UUID.randomUUID();

        // when
        completeVisit(staffMember.mutate().defaultHeader(HEADER, correlationId).build(), visitId);

        // then
        await().untilAsserted(() -> assertThat(logLinesWithMessage(output, "Completed Appointment " + appointmentId))
                .singleElement()
                .satisfies(line ->
                        assertThat(line.path("correlationId").asString()).isEqualTo(correlationId)));
    }

    private static List<JsonNode> logLinesWithMessage(CapturedOutput output, String message) {
        return output.getOut()
                .lines()
                .filter(line -> line.startsWith("{"))
                .map(JSON::readTree)
                .filter(line -> message.equals(line.path("message").asString()))
                .toList();
    }
}
