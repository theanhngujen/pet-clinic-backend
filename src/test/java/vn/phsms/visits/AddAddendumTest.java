package vn.phsms.visits;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.LIST;
import static vn.phsms.visits.VisitsApi.addAddendum;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestAddAddendum;
import static vn.phsms.visits.VisitsApi.startVisit;
import static vn.phsms.visits.VisitsApi.writeMedicalRecord;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/**
 * Every test starts at 09:00 in Vietnam on Monday 1 June 2026, with a walk-in Visit whose assigned Veterinarian wrote
 * its Medical Record, and which is still open.
 */
class AddAddendumTest extends ApiTest {

    private UUID clinicId;
    private RestTestClient staffMember;
    private RestTestClient veterinarian;
    private UUID visitId;

    @BeforeEach
    void writeMedicalRecordOfWalkInVisit() {
        clinicId = createUniqueClinic();
        staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        var assigned = createStaffMember("VETERINARIAN", clinicId);
        veterinarian = signedIn(signIn(assigned.username(), assigned.password()));
        visitId = startVisit(staffMember, clinicId, addPetOfNewCustomer(staffMember), assigned.id());
        var weighed = recordWeight(staffMember, visitId, 4.35);
        writeMedicalRecord(veterinarian, visitId, "Otitis externa", weighed);
    }

    @Test
    void veterinarian_of_the_clinic_adds_an_addendum_with_author_and_timestamp_to_a_locked_medical_record() {
        // given
        completeVisit(staffMember, visitId);
        addAddendum(veterinarian, visitId, "Culture came back: yeast");
        clock.advance(Duration.ofHours(2));
        var colleague = createStaffMember("VETERINARIAN", clinicId);

        // when
        var response = requestAddAddendum(
                signedIn(signIn(colleague.username(), colleague.password())),
                visitId,
                Map.of("text", "Customer reports the itching stopped"));

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.id")
                .isEqualTo(visitId.toString())
                .jsonPath("$.medicalRecord.diagnosis")
                .isEqualTo("Otitis externa")
                .jsonPath("$.medicalRecord.addenda.length()")
                .isEqualTo(2)
                .jsonPath("$.medicalRecord.addenda[0].text")
                .isEqualTo("Culture came back: yeast")
                .jsonPath("$.medicalRecord.addenda[0].addedAt")
                .isEqualTo("2026-06-01T02:00:00Z")
                .jsonPath("$.medicalRecord.addenda[1].text")
                .isEqualTo("Customer reports the itching stopped")
                .jsonPath("$.medicalRecord.addenda[1].authorId")
                .isEqualTo(colleague.id().toString())
                .jsonPath("$.medicalRecord.addenda[1].authorUsername")
                .isEqualTo(colleague.username())
                .jsonPath("$.medicalRecord.addenda[1].addedAt")
                .isEqualTo("2026-06-01T04:00:00Z");
    }

    @Test
    void addenda_added_at_the_same_time_are_all_kept() throws Exception {
        // given
        completeVisit(staffMember, visitId);
        var texts = List.of("First", "Second", "Third", "Fourth", "Fifth");
        var adding = texts.stream()
                .map(text -> (Callable<String>) () -> requestAddAddendum(veterinarian, visitId, Map.of("text", text))
                        .returnResult()
                        .getStatus()
                        .toString())
                .toList();

        // when
        var answers = atOnce(adding);

        // then
        assertThat(answers).hasSize(5).containsOnly("201 CREATED");
        requestAddAddendum(veterinarian, visitId, Map.of("text", "Sixth"))
                .expectBody()
                .jsonPath("$.medicalRecord.addenda[*].text")
                .value(kept -> assertThat(kept)
                        .asInstanceOf(LIST)
                        .containsExactlyInAnyOrder("First", "Second", "Third", "Fourth", "Fifth", "Sixth"));
    }

    @Test
    void medical_record_of_an_open_visit_takes_no_addendum() {
        // given
        var stillOpen = visitId;

        // when
        var response = requestAddAddendum(veterinarian, stillOpen, Map.of("text", "Culture came back: yeast"));

        // then
        expectRefused(response, 409, "medical-record-not-locked");
    }

    @ParameterizedTest
    @MethodSource("refusedTexts")
    void addendum_has_text_that_is_not_blank_and_at_most_4000_characters(String text) {
        // given
        completeVisit(staffMember, visitId);

        // when
        var response = requestAddAddendum(veterinarian, visitId, Map.of("text", text));

        // then
        response.expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("validation-failed")
                .jsonPath("$.errors[0].field")
                .isEqualTo("text");
    }

    static List<String> refusedTexts() {
        return List.of("", " ", "a".repeat(4001));
    }

    @Test
    void veterinarian_cannot_add_an_addendum_to_a_visit_of_another_clinic() {
        // given
        completeVisit(staffMember, visitId);
        var veterinarianOfAnotherClinic = asNewStaffMember("VETERINARIAN");

        // when
        var response = requestAddAddendum(veterinarianOfAnotherClinic, visitId, Map.of("text", "Seen it before"));
        var unknown = requestAddAddendum(veterinarian, UUID.randomUUID(), Map.of("text", "Seen it before"));

        // then
        expectRefused(response, 404, "visit-not-found");
        expectRefused(unknown, 404, "visit-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "ADMIN", "CUSTOMER"})
    void only_veterinarians_add_an_addendum(String role) {
        // given
        completeVisit(staffMember, visitId);
        var notAVeterinarian = "CUSTOMER_SERVICE_STAFF".equals(role) ? staffMember : signedInAs(role);

        // when
        var response = requestAddAddendum(notAVeterinarian, visitId, Map.of("text", "Culture came back: yeast"));

        // then
        expectForbidden(response);
    }
}
