package vn.phsms.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.CustomersApi.currentCustomerId;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestMarkPet;
import static vn.phsms.scheduling.SchedulingApi.TUESDAY_MORNING;
import static vn.phsms.scheduling.SchedulingApi.atOnce;
import static vn.phsms.scheduling.SchedulingApi.bookAppointment;
import static vn.phsms.scheduling.SchedulingApi.checkIn;
import static vn.phsms.scheduling.SchedulingApi.createBookableClinic;
import static vn.phsms.scheduling.SchedulingApi.expectRemainingCapacities;
import static vn.phsms.scheduling.SchedulingApi.requestBookAppointment;
import static vn.phsms.scheduling.SchedulingApi.requestBookAtFrontDesk;
import static vn.phsms.scheduling.SchedulingApi.requestCancelAppointment;
import static vn.phsms.scheduling.SchedulingApi.requestCancelOwnAppointment;
import static vn.phsms.scheduling.SchedulingApi.requestCheckIn;
import static vn.phsms.scheduling.SchedulingApi.requestDailySchedule;
import static vn.phsms.visits.VisitsApi.requestOpenVisits;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/**
 * Every test starts at 09:00 in Vietnam on Monday 1 June 2026, with one Customer's Appointment for Tuesday 2 June at
 * 08:00 in one of the two places of that Time Slot.
 */
class CheckInAppointmentTest extends ApiTest {

    private UUID grooming;
    private UUID clinicId;
    private RestTestClient staffMember;
    private UUID veterinarianId;
    private RestTestClient customer;
    private UUID petId;
    private UUID appointmentId;

    @BeforeEach
    void bookAppointmentAtEight() {
        grooming = createUniqueServiceCategory();
        clinicId = createBookableClinic(asFirstAdmin(), grooming, 2, TUESDAY_MORNING);
        staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        veterinarianId = createStaffMember("VETERINARIAN", clinicId).id();
        customer = signedInAs("CUSTOMER");
        petId = addOwnPet(customer, dog("Vàng"));
        appointmentId = bookAppointment(customer, petId, clinicId, grooming, "2026-06-02T08:00");
    }

    @Test
    void check_in_makes_the_appointment_checked_in_and_starts_one_visit_for_its_pet() {
        // given
        var customerId = currentCustomerId(customer);

        // when
        var response = requestCheckIn(staffMember, appointmentId, veterinarianId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.visitId")
                .isNotEmpty()
                .jsonPath("$.appointment.id")
                .isEqualTo(appointmentId.toString())
                .jsonPath("$.appointment.state")
                .isEqualTo("CHECKED_IN");
        requestOpenVisits(staffMember, clinicId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(1)
                .jsonPath("$[0].appointmentId")
                .isEqualTo(appointmentId.toString())
                .jsonPath("$[0].petId")
                .isEqualTo(petId.toString())
                .jsonPath("$[0].customerId")
                .isEqualTo(customerId.toString())
                .jsonPath("$[0].veterinarianId")
                .isEqualTo(veterinarianId.toString())
                .jsonPath("$[0].emergency")
                .isEqualTo(false)
                .jsonPath("$[0].startedAt")
                .isEqualTo("2026-06-01T02:00:00Z");
        expectAppointmentState("CHECKED_IN");
        expectRemainingCapacities(staffMember, clinicId, grooming, 1, 2);
    }

    @Test
    void veterinarian_of_another_clinic_cannot_be_assigned_at_check_in() {
        // given
        var veterinarianOfAnotherClinic = createStaffMember("VETERINARIAN");

        // when
        var response = requestCheckIn(staffMember, appointmentId, veterinarianOfAnotherClinic.id());

        // then
        expectRefused(response, 404, "veterinarian-not-found");
        expectAppointmentState("BOOKED");
        expectOpenVisits(0);
    }

    @Test
    void check_in_assigns_a_veterinarian() {
        // given
        Map<String, Object> withoutVeterinarian = Map.of();

        // when
        var response = requestCheckIn(staffMember, appointmentId, withoutVeterinarian);

        // then
        response.expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("validation-failed")
                .jsonPath("$.errors[0].field")
                .isEqualTo("veterinarianId");
    }

    @Test
    void checked_in_appointment_cannot_be_checked_in_again() {
        // given
        checkIn(staffMember, appointmentId, veterinarianId);

        // when
        var response = requestCheckIn(staffMember, appointmentId, veterinarianId);

        // then
        expectRefused(response, 409, "appointment-not-booked");
        expectOpenVisits(1);
    }

    @RepeatedTest(5)
    void appointment_checked_in_twice_at_once_starts_one_visit() throws Exception {
        // given
        Callable<String> checkingIn = () -> checkInStateOrCode(staffMember, appointmentId, veterinarianId);

        // when
        var answers = atOnce(List.of(checkingIn, checkingIn));

        // then
        // The second is refused by the version when both read the Booked Appointment, otherwise by its state.
        assertThat(answers)
                .containsOnlyOnce("CHECKED_IN")
                .containsAnyOf("concurrent-modification", "appointment-not-booked");
        expectOpenVisits(1);
    }

    @Test
    void cancelled_appointment_cannot_be_checked_in() {
        // given
        requestCancelOwnAppointment(customer, appointmentId).expectStatus().isOk();

        // when
        var response = requestCheckIn(staffMember, appointmentId, veterinarianId);

        // then
        expectRefused(response, 409, "appointment-not-booked");
        expectOpenVisits(0);
    }

    @Test
    void checked_in_appointment_cannot_be_cancelled() {
        // given
        checkIn(staffMember, appointmentId, veterinarianId);

        // when
        var byCustomer = requestCancelOwnAppointment(customer, appointmentId);
        var byStaff = requestCancelAppointment(staffMember, appointmentId, "Khách gọi điện báo bận");

        // then
        expectRefused(byCustomer, 409, "appointment-not-booked");
        expectRefused(byStaff, 409, "appointment-not-booked");
        expectRemainingCapacities(staffMember, clinicId, grooming, 1, 2);
    }

    @Test
    void pet_with_a_checked_in_appointment_cannot_be_booked_again_in_the_same_time_slot() {
        // given
        checkIn(staffMember, appointmentId, veterinarianId);

        // when
        var atFrontDesk = requestBookAtFrontDesk(staffMember, clinicId, petId, grooming, "2026-06-02T08:00");
        var inTheApp = requestBookAppointment(customer, petId, clinicId, grooming, "2026-06-02T08:00");

        // then
        expectRefused(atFrontDesk, 409, "pet-already-booked");
        expectRefused(inTheApp, 409, "pet-already-booked");
        expectRemainingCapacities(staffMember, clinicId, grooming, 1, 2);
    }

    @Test
    void appointment_of_a_pet_that_is_no_longer_active_cannot_be_checked_in() {
        // given
        requestMarkPet(customer, petId, "mark-no-longer-owned").expectStatus().isOk();

        // when
        var response = requestCheckIn(staffMember, appointmentId, veterinarianId);

        // then
        expectRefused(response, 409, "pet-not-active");
        expectAppointmentState("BOOKED");
    }

    @Test
    void staff_cannot_check_in_an_appointment_of_another_clinic() {
        // given
        var otherClinicId = createUniqueClinic();
        var staffOfAnotherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF", otherClinicId);
        var theirVeterinarian = createStaffMember("VETERINARIAN", otherClinicId);

        // when
        var response = requestCheckIn(staffOfAnotherClinic, appointmentId, theirVeterinarian.id());
        var unknown = requestCheckIn(staffMember, UUID.randomUUID(), veterinarianId);

        // then
        expectRefused(response, 404, "appointment-not-found");
        expectRefused(unknown, 404, "appointment-not-found");
        expectAppointmentState("BOOKED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "VETERINARIAN", "CUSTOMER"})
    void only_customer_service_staff_check_in_an_appointment(String role) {
        // given
        var notCustomerServiceStaff = signedInAs(role);

        // when
        var response = requestCheckIn(notCustomerServiceStaff, appointmentId, veterinarianId);

        // then
        expectForbidden(response);
    }

    private void expectAppointmentState(String state) {
        requestDailySchedule(staffMember, clinicId, "2026-06-02")
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[0].appointments[0].state")
                .isEqualTo(state);
    }

    private void expectOpenVisits(int count) {
        requestOpenVisits(staffMember, clinicId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(count);
    }

    /** Checks in and returns the state of the Appointment, or the error code when it is refused. */
    private static String checkInStateOrCode(RestTestClient staffMember, UUID appointmentId, UUID veterinarianId) {
        var answer = requestCheckIn(staffMember, appointmentId, veterinarianId)
                .returnResult(CheckInAnswer.class)
                .getResponseBody();
        return answer.appointment() == null
                ? answer.code()
                : answer.appointment().state();
    }

    /** The Appointment a check-in answers, or the error code of a refusal. */
    private record CheckInAnswer(CheckedIn appointment, String code) {}

    private record CheckedIn(String state) {}
}
