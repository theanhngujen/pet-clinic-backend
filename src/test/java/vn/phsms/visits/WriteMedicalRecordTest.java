package vn.phsms.visits;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.medicalRecord;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestWriteMedicalRecord;
import static vn.phsms.visits.VisitsApi.startVisit;
import static vn.phsms.visits.VisitsApi.writeMedicalRecord;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** Every test starts with an open walk-in Visit, at version 0, whose assigned Veterinarian is signed in. */
class WriteMedicalRecordTest extends ApiTest {

    private UUID clinicId;
    private RestTestClient staffMember;
    private RestTestClient veterinarian;
    private UUID visitId;

    @BeforeEach
    void startWalkInVisit() {
        clinicId = createUniqueClinic();
        staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        var assigned = createStaffMember("VETERINARIAN", clinicId);
        veterinarian = signedIn(signIn(assigned.username(), assigned.password()));
        visitId = startVisit(staffMember, clinicId, addPetOfNewCustomer(staffMember), assigned.id());
    }

    @Test
    void veterinarian_writes_the_medical_record_of_an_open_visit() {
        // given
        var version = 0;

        // when
        var response = requestWriteMedicalRecord(veterinarian, visitId, medicalRecord("Otitis externa", version));

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.id")
                .isEqualTo(visitId.toString())
                .jsonPath("$.version")
                .isEqualTo(1)
                .jsonPath("$.medicalRecord.symptoms")
                .isEqualTo("Itching behind the ears")
                .jsonPath("$.medicalRecord.diagnosis")
                .isEqualTo("Otitis externa")
                .jsonPath("$.medicalRecord.treatmentPlan")
                .isEqualTo("Ear drops twice a day for a week")
                .jsonPath("$.medicalRecord.internalNote")
                .isEqualTo("Customer seemed unsure about the diet")
                .jsonPath("$.medicalRecord.addenda")
                .isEmpty();
    }

    @Test
    void veterinarian_updates_the_medical_record_based_on_the_version_last_read() {
        // given
        var version = writeMedicalRecord(veterinarian, visitId, "Otitis externa", 0);

        // when
        var outdated = requestWriteMedicalRecord(veterinarian, visitId, medicalRecord("Otitis media", 0));
        var current = requestWriteMedicalRecord(
                veterinarian, visitId, Map.of("diagnosis", "Otitis media", "version", version));

        // then
        expectRefused(outdated, 409, "concurrent-modification");
        current.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.medicalRecord.diagnosis")
                .isEqualTo("Otitis media")
                .jsonPath("$.medicalRecord.symptoms")
                .isEmpty()
                .jsonPath("$.medicalRecord.internalNote")
                .isEmpty();
    }

    @Test
    void only_the_veterinarian_assigned_to_the_visit_writes_its_medical_record() {
        // given
        var anotherVeterinarian = asNewStaffMember("VETERINARIAN", clinicId);

        // when
        var response = requestWriteMedicalRecord(anotherVeterinarian, visitId, medicalRecord("Otitis externa", 0));

        // then
        expectRefused(response, 403, "not-assigned-veterinarian");
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "ADMIN", "CUSTOMER"})
    void only_veterinarians_write_a_medical_record(String role) {
        // given
        var notAVeterinarian = "CUSTOMER_SERVICE_STAFF".equals(role) ? staffMember : signedInAs(role);

        // when
        var response = requestWriteMedicalRecord(notAVeterinarian, visitId, medicalRecord("Otitis externa", 0));

        // then
        expectForbidden(response);
    }

    @Test
    void veterinarian_cannot_write_the_medical_record_of_a_visit_of_another_clinic() {
        // given
        var veterinarianOfAnotherClinic = asNewStaffMember("VETERINARIAN");

        // when
        var response =
                requestWriteMedicalRecord(veterinarianOfAnotherClinic, visitId, medicalRecord("Otitis externa", 0));
        var unknown = requestWriteMedicalRecord(veterinarian, UUID.randomUUID(), medicalRecord("Otitis externa", 0));

        // then
        expectRefused(response, 404, "visit-not-found");
        expectRefused(unknown, 404, "visit-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"symptoms", "diagnosis", "treatmentPlan", "internalNote"})
    void each_part_of_the_medical_record_has_at_most_4000_characters(String part) {
        // given
        var medicalRecord = new HashMap<>(medicalRecord("Otitis externa", 0));
        medicalRecord.put(part, "a".repeat(4001));

        // when
        var response = requestWriteMedicalRecord(veterinarian, visitId, medicalRecord);

        // then
        response.expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("validation-failed")
                .jsonPath("$.errors[0].field")
                .isEqualTo(part);
    }

    @ParameterizedTest
    @ValueSource(strings = {"symptoms", "diagnosis", "treatmentPlan", "internalNote"})
    void blank_part_of_the_medical_record_is_not_written(String part) {
        // given
        var medicalRecord = new HashMap<>(medicalRecord("Otitis externa", 0));
        medicalRecord.put(part, " \n");

        // when
        var response = requestWriteMedicalRecord(veterinarian, visitId, medicalRecord);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.medicalRecord." + part)
                .value(written -> assertThat(written).isNull());
    }

    @ParameterizedTest
    @ValueSource(strings = {"symptoms", "diagnosis", "treatmentPlan", "internalNote"})
    void spaces_around_a_part_of_the_medical_record_are_dropped(String part) {
        // given
        var medicalRecord = new HashMap<>(medicalRecord("Otitis externa", 0));
        medicalRecord.put(part, " Left ear\nRight ear \n");

        // when
        var response = requestWriteMedicalRecord(veterinarian, visitId, medicalRecord);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.medicalRecord." + part)
                .isEqualTo("Left ear\nRight ear");
    }

    @Test
    void medical_record_carries_the_version_of_the_visit() {
        // given
        Map<String, Object> withoutVersion = Map.of("diagnosis", "Otitis externa");

        // when
        var response = requestWriteMedicalRecord(veterinarian, visitId, withoutVersion);

        // then
        expectRefused(response, 400, "validation-failed");
    }

    @Test
    void medical_record_of_a_completed_visit_is_locked() {
        // given
        var weighed = recordWeight(staffMember, visitId, 4.35);
        var written = writeMedicalRecord(veterinarian, visitId, "Otitis externa", weighed);
        completeVisit(staffMember, visitId);

        // when
        var response = requestWriteMedicalRecord(veterinarian, visitId, medicalRecord("Otitis media", written + 1));

        // then
        expectRefused(response, 409, "medical-record-locked");
    }
}
