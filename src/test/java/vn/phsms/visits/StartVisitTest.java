package vn.phsms.visits;

import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestMarkPet;
import static vn.phsms.scheduling.SchedulingApi.TUESDAY_MORNING;
import static vn.phsms.scheduling.SchedulingApi.createBookableClinic;
import static vn.phsms.scheduling.SchedulingApi.expectRemainingCapacities;
import static vn.phsms.staff.StaffApi.requestDeactivateStaffMember;
import static vn.phsms.visits.VisitsApi.requestStartVisit;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/**
 * Every test starts at 09:00 in Vietnam on Monday 1 June 2026, when the Clinic is closed: it opens on Tuesdays only. A
 * Customer without a Customer Account brings their Pet.
 */
class StartVisitTest extends ApiTest {

    private UUID grooming;
    private UUID clinicId;
    private RestTestClient staffMember;
    private NewStaffMember veterinarian;
    private UUID customerId;
    private UUID petId;

    @BeforeEach
    void customerBringsTheirPet() {
        grooming = createUniqueServiceCategory();
        clinicId = createBookableClinic(asFirstAdmin(), grooming, 2, TUESDAY_MORNING);
        staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        veterinarian = createStaffMember("VETERINARIAN", clinicId);
        customerId = createCustomer(staffMember, "Nguyễn Thị Hoa", uniquePhoneNumber());
        petId = addPetOfCustomer(staffMember, customerId, dog("Vàng"));
    }

    @Test
    void staff_start_a_walk_in_visit_without_an_appointment() {
        // given
        var emergency = false;

        // when
        var response = requestStartVisit(staffMember, clinicId, petId, veterinarian.id(), emergency);

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.id")
                .isNotEmpty()
                .jsonPath("$.state")
                .isEqualTo("OPEN")
                .jsonPath("$.emergency")
                .isEqualTo(false)
                .jsonPath("$.appointmentId")
                .isEmpty()
                .jsonPath("$.clinicId")
                .isEqualTo(clinicId.toString())
                .jsonPath("$.customerId")
                .isEqualTo(customerId.toString())
                .jsonPath("$.customerName")
                .isEqualTo("Nguyễn Thị Hoa")
                .jsonPath("$.petId")
                .isEqualTo(petId.toString())
                .jsonPath("$.petName")
                .isEqualTo("Vàng")
                .jsonPath("$.veterinarianId")
                .isEqualTo(veterinarian.id().toString())
                .jsonPath("$.veterinarianUsername")
                .isEqualTo(veterinarian.username())
                .jsonPath("$.weightKg")
                .isEmpty()
                .jsonPath("$.startedAt")
                .isEqualTo("2026-06-01T02:00:00Z")
                .jsonPath("$.completedAt")
                .isEmpty();
    }

    @Test
    void emergency_visit_starts_outside_opening_hours() {
        // given
        var emergency = true;

        // when
        var response = requestStartVisit(staffMember, clinicId, petId, veterinarian.id(), emergency);

        // then
        response.expectStatus().isCreated().expectBody().jsonPath("$.emergency").isEqualTo(true);
    }

    /** The Time Slot that has started is offered no more, so its places are read with the clock set back. */
    @Test
    void emergency_visit_during_a_time_slot_takes_no_place_in_it() {
        // given
        clock.set(Instant.parse("2026-06-02T01:10:00Z")); // 08:10 in Vietnam
        var staffMemberAtWork = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);

        // when
        var response = requestStartVisit(staffMemberAtWork, clinicId, petId, veterinarian.id(), true);

        // then
        response.expectStatus().isCreated();
        clock.set(DEFAULT_NOW);
        expectRemainingCapacities(staffMember, clinicId, grooming, 2, 2);
    }

    @Test
    void only_an_active_veterinarian_of_the_clinic_can_be_assigned() {
        // given
        var veterinarianOfAnotherClinic = createStaffMember("VETERINARIAN");
        var customerServiceStaff = createStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        var deactivated = createStaffMember("VETERINARIAN", clinicId);
        requestDeactivateStaffMember(asFirstAdmin(), deactivated.id())
                .expectStatus()
                .isOk();

        // when
        var ofAnotherClinic = requestStartVisit(staffMember, clinicId, petId, veterinarianOfAnotherClinic.id(), false);
        var notAVeterinarian = requestStartVisit(staffMember, clinicId, petId, customerServiceStaff.id(), false);
        var noLongerActive = requestStartVisit(staffMember, clinicId, petId, deactivated.id(), false);
        var unknown = requestStartVisit(staffMember, clinicId, petId, UUID.randomUUID(), false);

        // then
        expectRefused(ofAnotherClinic, 404, "veterinarian-not-found");
        expectRefused(notAVeterinarian, 404, "veterinarian-not-found");
        expectRefused(noLongerActive, 404, "veterinarian-not-found");
        expectRefused(unknown, 404, "veterinarian-not-found");
    }

    @Test
    void unknown_pet_or_pet_that_is_no_longer_active_cannot_start_a_visit() {
        // given
        requestMarkPet(staffMember, petId, "mark-deceased").expectStatus().isOk();

        // when
        var deceased = requestStartVisit(staffMember, clinicId, petId, veterinarian.id(), false);
        var unknown = requestStartVisit(staffMember, clinicId, UUID.randomUUID(), veterinarian.id(), false);

        // then
        expectRefused(deceased, 409, "pet-not-active");
        expectRefused(unknown, 404, "pet-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"petId", "veterinarianId", "emergency"})
    void visit_names_its_pet_its_veterinarian_and_whether_it_is_an_emergency(String missing) {
        // given
        var visit = new HashMap<String, Object>(
                Map.of("petId", petId, "veterinarianId", veterinarian.id(), "emergency", false));
        visit.remove(missing);

        // when
        var response = requestStartVisit(staffMember, clinicId, visit);

        // then
        response.expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("validation-failed")
                .jsonPath("$.errors[0].field")
                .isEqualTo(missing);
    }

    @Test
    void staff_cannot_start_a_visit_at_another_clinic() {
        // given
        var staffOfAnotherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var response = requestStartVisit(staffOfAnotherClinic, clinicId, petId, veterinarian.id(), false);

        // then
        expectRefused(response, 403, "not-your-clinic");
    }

    @Test
    void only_customer_service_staff_can_start_a_visit() {
        // given
        var signedInVeterinarian = asNewStaffMember("VETERINARIAN", clinicId);

        // when
        var byVeterinarian = requestStartVisit(signedInVeterinarian, clinicId, petId, veterinarian.id(), true);
        var byAdmin = requestStartVisit(asFirstAdmin(), clinicId, petId, veterinarian.id(), true);
        var byCustomer = requestStartVisit(signedInAs("CUSTOMER"), clinicId, petId, veterinarian.id(), true);

        // then
        expectForbidden(byVeterinarian);
        expectForbidden(byAdmin);
        expectForbidden(byCustomer);
    }
}
