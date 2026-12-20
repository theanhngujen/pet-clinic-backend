package vn.phsms.scheduling;

import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.scheduling.SchedulingApi.OWN_APPOINTMENTS;
import static vn.phsms.scheduling.SchedulingApi.TUESDAY_MORNING;
import static vn.phsms.scheduling.SchedulingApi.bookAppointment;
import static vn.phsms.scheduling.SchedulingApi.createBookableClinic;
import static vn.phsms.scheduling.SchedulingApi.expectRemainingCapacities;
import static vn.phsms.scheduling.SchedulingApi.requestCancelAppointment;
import static vn.phsms.scheduling.SchedulingApi.requestCancelOwnAppointment;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;

/**
 * Every test starts at 09:00 in Vietnam on Monday 1 June 2026, with one Customer's Appointment for Tuesday 2 June at
 * 08:00 in the only place of that Time Slot.
 */
class CancelAppointmentAtFrontDeskTest extends ApiTest {

    private UUID grooming;
    private UUID clinicId;
    private RestTestClient customer;
    private UUID appointmentId;

    @BeforeEach
    void bookTheOnlyPlace() {
        grooming = createUniqueServiceCategory();
        clinicId = createBookableClinic(asFirstAdmin(), grooming, 1, TUESDAY_MORNING);
        customer = signedInAs("CUSTOMER");
        appointmentId =
                bookAppointment(customer, addOwnPet(customer, dog("Vàng")), clinicId, grooming, "2026-06-02T08:00");
    }

    @Test
    void staff_cancel_an_appointment_of_their_clinic_with_a_reason_and_free_its_place() {
        // given
        var staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);

        // when
        var response = requestCancelAppointment(staffMember, appointmentId, " Khách gọi điện báo bận ");

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.id")
                .isEqualTo(appointmentId.toString())
                .jsonPath("$.state")
                .isEqualTo("CANCELLED")
                .jsonPath("$.startsAt")
                .isEqualTo("2026-06-02T08:00")
                .jsonPath("$.petName")
                .isEqualTo("Vàng")
                .jsonPath("$.cancellationReason")
                .isEqualTo("Khách gọi điện báo bận");
        expectRemainingCapacities(staffMember, clinicId, grooming, 1, 1);
    }

    @Test
    void customer_sees_the_appointment_staff_cancelled_without_the_reason() {
        // given
        var staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);

        // when
        requestCancelAppointment(staffMember, appointmentId, "Bác sĩ nghỉ ốm")
                .expectStatus()
                .isOk();

        // then
        customer.get()
                .uri(OWN_APPOINTMENTS + "/upcoming")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[0].state")
                .isEqualTo("CANCELLED")
                .jsonPath("$[0].cancellationReason")
                .doesNotExist();
    }

    /** At 07:59 and 08:10 in Vietnam, when the Customer can no longer cancel. */
    @ParameterizedTest
    @ValueSource(strings = {"2026-06-02T00:59:00Z", "2026-06-02T01:10:00Z"})
    void staff_can_cancel_right_before_the_time_slot_and_after_it_started(Instant now) {
        // given
        clock.set(now);
        var staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);

        // when
        var response = requestCancelAppointment(staffMember, appointmentId, "Khách gọi điện báo bận");

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.state").isEqualTo("CANCELLED");
    }

    @Test
    void staff_must_give_a_reason_of_at_most_500_characters() {
        // given
        var staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);

        // when
        var withoutReason = requestCancelAppointment(staffMember, appointmentId, Map.of());
        var blankReason = requestCancelAppointment(staffMember, appointmentId, "  ");
        var tooLongReason = requestCancelAppointment(staffMember, appointmentId, "ă".repeat(501));
        var longestReason = requestCancelAppointment(staffMember, appointmentId, "ă".repeat(500));

        // then
        for (var refused : new ResponseSpec[] {withoutReason, blankReason, tooLongReason}) {
            refused.expectStatus()
                    .isBadRequest()
                    .expectBody()
                    .jsonPath("$.code")
                    .isEqualTo("validation-failed")
                    .jsonPath("$.errors[0].field")
                    .isEqualTo("reason");
        }
        longestReason.expectStatus().isOk();
    }

    @Test
    void staff_cannot_cancel_an_appointment_of_another_clinic() {
        // given
        var staffOfAnotherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var response = requestCancelAppointment(staffOfAnotherClinic, appointmentId, "Khách gọi điện báo bận");
        var unknown = requestCancelAppointment(staffOfAnotherClinic, UUID.randomUUID(), "Khách gọi điện báo bận");

        // then
        expectRefused(response, 404, "appointment-not-found");
        expectRefused(unknown, 404, "appointment-not-found");
        expectRemainingCapacities(customer, clinicId, grooming, 0, 1);
    }

    @Test
    void staff_cannot_cancel_an_appointment_its_customer_already_cancelled() {
        // given
        requestCancelOwnAppointment(customer, appointmentId).expectStatus().isOk();
        var staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);

        // when
        var response = requestCancelAppointment(staffMember, appointmentId, "Khách gọi điện báo bận");

        // then
        expectRefused(response, 409, "appointment-not-booked");
        expectRemainingCapacities(customer, clinicId, grooming, 1, 1);
    }

    @Test
    void only_customer_service_staff_can_cancel_at_the_front_desk() {
        // given
        var veterinarian = asNewStaffMember("VETERINARIAN", clinicId);

        // when
        var byVeterinarian = requestCancelAppointment(veterinarian, appointmentId, "Bác sĩ nghỉ ốm");
        var byAdmin = requestCancelAppointment(asFirstAdmin(), appointmentId, "Bác sĩ nghỉ ốm");
        var byCustomer = requestCancelAppointment(customer, appointmentId, "Bận đột xuất");

        // then
        expectForbidden(byVeterinarian);
        expectForbidden(byAdmin);
        expectForbidden(byCustomer);
    }
}
