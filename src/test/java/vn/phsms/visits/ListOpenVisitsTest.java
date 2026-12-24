package vn.phsms.visits;

import static vn.phsms.clinics.ClinicsApi.requestDeactivateClinic;
import static vn.phsms.visits.VisitsApi.requestOpenVisits;
import static vn.phsms.visits.VisitsApi.startVisit;
import static vn.phsms.visits.VisitsApi.writeMedicalRecord;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

class ListOpenVisitsTest extends ApiTest {

    private UUID clinicId;
    private RestTestClient staffMember;
    private UUID veterinarianId;
    private UUID petId;

    @BeforeEach
    void customerBringsTheirPet() {
        clinicId = createUniqueClinic();
        staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        veterinarianId = createStaffMember("VETERINARIAN", clinicId).id();
        petId = addPetOfNewCustomer(staffMember);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN"})
    void staff_list_the_open_visits_of_their_clinic_only_earliest_started_first(String role) {
        // given
        var first = startVisit(staffMember, clinicId, petId, veterinarianId);
        clock.advance(Duration.ofMinutes(1));
        var second = startVisit(staffMember, clinicId, petId, veterinarianId);
        var otherClinicId = createUniqueClinic();
        startVisit(
                asNewStaffMember("CUSTOMER_SERVICE_STAFF", otherClinicId),
                otherClinicId,
                petId,
                createStaffMember("VETERINARIAN", otherClinicId).id());

        // when
        var response = requestOpenVisits(asNewStaffMember(role, clinicId), clinicId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(2)
                .jsonPath("$[0].id")
                .isEqualTo(first.toString())
                .jsonPath("$[0].petName")
                .isEqualTo("Vàng")
                .jsonPath("$[1].id")
                .isEqualTo(second.toString());
    }

    @Test
    void clinic_without_open_visits_has_an_empty_list() {
        // given
        var withoutVisits = clinicId;

        // when
        var response = requestOpenVisits(staffMember, withoutVisits);

        // then
        response.expectStatus().isOk().expectBody().json("[]", JsonCompareMode.STRICT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN"})
    void staff_cannot_list_the_open_visits_of_another_clinic(String role) {
        // given
        var staffOfAnotherClinic = asNewStaffMember(role);

        // when
        var response = requestOpenVisits(staffOfAnotherClinic, clinicId);

        // then
        expectRefused(response, 403, "not-your-clinic");
    }

    @Test
    void admin_lists_the_open_visits_of_every_clinic_with_internal_notes_as_its_staff_do() {
        // given
        startVisitWithInternalNote(clinicId);
        var otherClinicId = createUniqueClinic();
        startVisitWithInternalNote(otherClinicId);

        // when
        var openVisits = requestOpenVisits(asFirstAdmin(), clinicId);
        var otherOpenVisits = requestOpenVisits(asFirstAdmin(), otherClinicId);

        // then
        expectSameRecords(openVisits, requestOpenVisits(staffMember, clinicId));
        expectSameRecords(
                otherOpenVisits,
                requestOpenVisits(asNewStaffMember("CUSTOMER_SERVICE_STAFF", otherClinicId), otherClinicId));
        requestOpenVisits(asFirstAdmin(), clinicId)
                .expectBody()
                .jsonPath("$[0].medicalRecord.internalNote")
                .isEqualTo("Customer seemed unsure about the diet");
    }

    @Test
    void admin_lists_the_open_visits_of_a_deactivated_clinic() {
        // given
        var visitId = startVisit(staffMember, clinicId, petId, veterinarianId);
        requestDeactivateClinic(asFirstAdmin(), clinicId).expectStatus().isOk();

        // when
        var response = requestOpenVisits(asFirstAdmin(), clinicId);

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$[0].id").isEqualTo(visitId.toString());
    }

    @Test
    void open_visits_of_an_unknown_clinic_are_not_found_for_an_admin() {
        // given
        var unknownClinicId = UUID.randomUUID();

        // when
        var response = requestOpenVisits(asFirstAdmin(), unknownClinicId);

        // then
        expectRefused(response, 404, "clinic-not-found");
    }

    @Test
    void customer_cannot_list_the_open_visits_of_a_clinic() {
        // given
        var customer = signedInAs("CUSTOMER");

        // when
        var response = requestOpenVisits(customer, clinicId);

        // then
        expectForbidden(response);
    }

    /** Starts a walk-in Visit of the Pet at this Clinic whose Veterinarian wrote an Internal Note. */
    private void startVisitWithInternalNote(UUID visitedClinicId) {
        var veterinarian = createStaffMember("VETERINARIAN", visitedClinicId);
        var visitId = startVisit(
                asNewStaffMember("CUSTOMER_SERVICE_STAFF", visitedClinicId), visitedClinicId, petId, veterinarian.id());
        writeMedicalRecord(
                signedIn(signIn(veterinarian.username(), veterinarian.password())), visitId, "Otitis externa", 0);
    }
}
