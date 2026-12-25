package vn.phsms.visits;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.MicrochipsApi.recordMicrochip;
import static vn.phsms.customers.MicrochipsApi.requestPetsWithMicrochip;
import static vn.phsms.customers.PetsApi.requestMarkPet;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.implantMicrochip;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestImplantMicrochip;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ImplantMicrochipTest extends WithVisitForImplant {

    @Test
    void veterinarian_records_an_implant_and_the_pet_shows_its_number_date_and_clinic() {
        // when
        var response = requestImplantMicrochip(veterinarian, visitId, Map.of("number", number));

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.visitId")
                .isEqualTo(visitId.toString())
                .jsonPath("$.petId")
                .isEqualTo(petId.toString())
                .jsonPath("$.number")
                .isEqualTo(number)
                .jsonPath("$.implantedOn")
                .isEqualTo("2026-06-01");
        pet().jsonPath("$.microchip.number")
                .isEqualTo(number)
                .jsonPath("$.microchip.implantedOn")
                .isEqualTo("2026-06-01")
                .jsonPath("$.microchip.visitId")
                .isEqualTo(visitId.toString())
                .jsonPath("$.microchip.clinicId")
                .isEqualTo(clinicId.toString())
                .jsonPath("$.microchip.clinicName")
                .isEqualTo(clinicName);
    }

    @Test
    void pet_found_by_the_number_of_its_implant_shows_the_visit_and_clinic_of_the_implant() {
        // given
        implantMicrochip(veterinarian, visitId, number);

        // when
        var response = requestPetsWithMicrochip(customerServiceStaff, number);

        // then
        expectRecords(response, petId)
                .jsonPath("$[0].microchip.visitId")
                .isEqualTo(visitId.toString())
                .jsonPath("$[0].microchip.clinicName")
                .isEqualTo(clinicName);
    }

    @Test
    void veterinarian_records_an_implant_at_a_visit_assigned_to_a_colleague() {
        // given
        var colleague = asNewStaffMember("VETERINARIAN", clinicId);

        // when
        var response = requestImplantMicrochip(colleague, visitId, Map.of("number", number));

        // then
        response.expectStatus().isCreated();
    }

    @Test
    void implantation_date_is_the_local_date_in_vietnam() {
        // given
        clock.set(Instant.parse("2026-06-01T17:30:00Z"));
        var veterinarianAfterMidnight = asNewStaffMember("VETERINARIAN", clinicId);

        // when
        var response = requestImplantMicrochip(veterinarianAfterMidnight, visitId, Map.of("number", number));

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.implantedOn")
                .isEqualTo("2026-06-02");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "94100001234567", "9410000123456789", "94100001234567A", " 941000012345678"})
    void number_that_is_not_exactly_15_digits_is_refused(String notANumber) {
        // when
        var response = requestImplantMicrochip(veterinarian, visitId, Map.of("number", notANumber));

        // then
        expectRefused(response, 400, "invalid-microchip-number");
        expectNothingRecorded();
    }

    @Test
    void implant_without_its_number_is_refused() {
        // when
        var response = requestImplantMicrochip(veterinarian, visitId, Map.of());

        // then
        expectInvalid(response, "number");
        expectNothingRecorded();
    }

    @Test
    void number_another_active_pet_has_is_refused_with_duplicate_microchip() {
        // given
        recordMicrochip(customerServiceStaff, addPetOfNewCustomer(customerServiceStaff), number);

        // when
        var response = requestImplantMicrochip(veterinarian, visitId, Map.of("number", number));

        // then
        expectRefused(response, 409, "duplicate-microchip");
        expectNothingRecorded();
    }

    @RepeatedTest(value = 5, failureThreshold = 1)
    void number_implanted_in_several_pets_at_once_is_accepted_for_one_of_them() throws Exception {
        // given
        var requests = new ArrayList<Callable<String>>();
        for (var i = 0; i < 4; i++) {
            var otherPetId = addPetOfNewCustomer(customerServiceStaff);
            var id = startVisit(customerServiceStaff, clinicId, otherPetId, assigned.id());
            requests.add(() -> codeOf(requestImplantMicrochip(veterinarian, id, Map.of("number", number))));
        }

        // when
        var answers = atOnce(requests);

        // then
        assertThat(answers)
                .containsExactlyInAnyOrder(
                        "accepted", "duplicate-microchip", "duplicate-microchip", "duplicate-microchip");
    }

    @ParameterizedTest
    @ValueSource(strings = {"mark-deceased", "mark-no-longer-owned"})
    void pet_that_is_no_longer_active_gets_no_implant(String stateChange) {
        // given
        requestMarkPet(customerServiceStaff, petId, stateChange).expectStatus().isOk();

        // when
        var response = requestImplantMicrochip(veterinarian, visitId, Map.of("number", number));

        // then
        expectRefused(response, 409, "pet-not-active");
        expectNothingRecorded();
    }

    @Test
    void completed_visit_takes_no_implant() {
        // given
        recordWeight(customerServiceStaff, visitId, 12.5);
        completeVisit(customerServiceStaff, visitId);

        // when
        var response = requestImplantMicrochip(veterinarian, visitId, Map.of("number", number));

        // then
        expectRefused(response, 409, "visit-not-open");
        expectNothingRecorded();
    }

    @Test
    void visit_of_another_clinic_and_an_unknown_one_are_refused_with_visit_not_found() {
        // given
        var veterinarianOfAnotherClinic = asNewStaffMember("VETERINARIAN");

        // when
        var atAnotherClinic = requestImplantMicrochip(veterinarianOfAnotherClinic, visitId, Map.of("number", number));
        var atUnknown = requestImplantMicrochip(veterinarian, UUID.randomUUID(), Map.of("number", number));

        // then
        expectRefused(atAnotherClinic, 404, "visit-not-found");
        expectRefused(atUnknown, 404, "visit-not-found");
        expectNothingRecorded();
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "ADMIN", "CUSTOMER"})
    void only_a_veterinarian_records_an_implant(String role) {
        // given
        var notAVeterinarian = role.equals("CUSTOMER_SERVICE_STAFF") ? customerServiceStaff : signedInAs(role);

        // when
        var response = requestImplantMicrochip(notAVeterinarian, visitId, Map.of("number", number));

        // then
        expectForbidden(response);
        expectNothingRecorded();
    }
}
