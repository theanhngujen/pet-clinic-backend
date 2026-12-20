package vn.phsms.visits;

import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestOpenVisits;
import static vn.phsms.visits.VisitsApi.requestRecordWeight;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** Every test starts with an open walk-in Visit whose weight is not recorded yet, at version 0. */
class RecordWeightTest extends ApiTest {

    private UUID clinicId;
    private RestTestClient staffMember;
    private UUID visitId;

    @BeforeEach
    void startWalkInVisit() {
        clinicId = createUniqueClinic();
        staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        var petId = addPetOfCustomer(
                staffMember, createCustomer(staffMember, "Nguyễn Thị Hoa", uniquePhoneNumber()), dog("Vàng"));
        visitId = startVisit(
                staffMember,
                clinicId,
                petId,
                createStaffMember("VETERINARIAN", clinicId).id());
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN"})
    void staff_record_the_weight_of_the_pet_at_the_visit(String role) {
        // given
        var sameClinicStaff = asNewStaffMember(role, clinicId);

        // when
        var response = requestRecordWeight(sameClinicStaff, visitId, 4.35, 0);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.id")
                .isEqualTo(visitId.toString())
                .jsonPath("$.weightKg")
                .isEqualTo(4.35)
                .jsonPath("$.version")
                .isEqualTo(1);
        requestOpenVisits(staffMember, clinicId)
                .expectBody()
                .jsonPath("$[0].weightKg")
                .isEqualTo(4.35);
    }

    @Test
    void weight_based_on_an_outdated_version_of_the_visit_is_refused_as_concurrent_modification() {
        // given
        var version = recordWeight(staffMember, visitId, 4.35);

        // when
        var outdated = requestRecordWeight(staffMember, visitId, 5, 0);
        var current = requestRecordWeight(staffMember, visitId, 5, version);

        // then
        expectRefused(outdated, 409, "concurrent-modification");
        current.expectStatus().isOk().expectBody().jsonPath("$.weightKg").isEqualTo(5.0);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -1, 1000, 4.355})
    void weight_is_more_than_zero_and_below_1000_kg_with_at_most_two_decimals(double weightKg) {
        // given
        var version = 0;

        // when
        var response = requestRecordWeight(staffMember, visitId, weightKg, version);

        // then
        response.expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("validation-failed")
                .jsonPath("$.errors[0].field")
                .isEqualTo("weightKg");
    }

    @Test
    void weight_and_version_must_be_given() {
        // given
        Map<String, Object> withoutVersion = Map.of("weightKg", 4.35);
        Map<String, Object> withoutWeight = Map.of("version", 0);

        // when
        var versionMissing = requestRecordWeight(staffMember, visitId, withoutVersion);
        var weightMissing = requestRecordWeight(staffMember, visitId, withoutWeight);

        // then
        expectRefused(versionMissing, 400, "validation-failed");
        expectRefused(weightMissing, 400, "validation-failed");
    }

    @Test
    void weight_of_a_completed_visit_cannot_be_changed() {
        // given
        var version = recordWeight(staffMember, visitId, 4.35);
        completeVisit(staffMember, visitId);

        // when
        var response = requestRecordWeight(staffMember, visitId, 5, version + 1);

        // then
        expectRefused(response, 409, "visit-not-open");
    }

    @Test
    void staff_cannot_record_the_weight_at_a_visit_of_another_clinic() {
        // given
        var staffOfAnotherClinic = asNewStaffMember("VETERINARIAN");

        // when
        var response = requestRecordWeight(staffOfAnotherClinic, visitId, 4.35, 0);
        var unknown = requestRecordWeight(staffMember, UUID.randomUUID(), 4.35, 0);

        // then
        expectRefused(response, 404, "visit-not-found");
        expectRefused(unknown, 404, "visit-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "CUSTOMER"})
    void only_staff_of_a_clinic_record_a_weight(String role) {
        // given
        var notStaffOfAClinic = signedInAs(role);

        // when
        var response = requestRecordWeight(notStaffOfAClinic, visitId, 4.35, 0);

        // then
        expectForbidden(response);
    }
}
