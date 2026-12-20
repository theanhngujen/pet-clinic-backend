package vn.phsms.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.scheduling.SchedulingApi.OWN_APPOINTMENTS;
import static vn.phsms.scheduling.SchedulingApi.TUESDAY_MORNING;
import static vn.phsms.scheduling.SchedulingApi.atOnce;
import static vn.phsms.scheduling.SchedulingApi.bookAppointment;
import static vn.phsms.scheduling.SchedulingApi.createBookableClinic;
import static vn.phsms.scheduling.SchedulingApi.expectRemainingCapacities;
import static vn.phsms.scheduling.SchedulingApi.requestBookAppointment;
import static vn.phsms.scheduling.SchedulingApi.requestCancelOwnAppointment;
import static vn.phsms.scheduling.SchedulingApi.stateOrCodeOf;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.phsms.support.ApiTest;

/** Every test starts at 09:00 in Vietnam on Monday 1 June 2026; the Clinics open on Tuesday 2 June. */
class CancelOwnAppointmentTest extends ApiTest {

    @Test
    void cancelling_makes_the_appointment_cancelled_and_frees_its_place_in_the_time_slot() {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 1, TUESDAY_MORNING);
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));
        var appointmentId = bookAppointment(customer, petId, clinicId, grooming, "2026-06-02T08:00");

        // when
        var response = requestCancelOwnAppointment(customer, appointmentId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.id")
                .isEqualTo(appointmentId.toString())
                .jsonPath("$.state")
                .isEqualTo("CANCELLED")
                .jsonPath("$.petName")
                .isEqualTo("Vàng");
        customer.get()
                .uri(OWN_APPOINTMENTS + "/upcoming")
                .exchange()
                .expectBody()
                .jsonPath("$[0].state")
                .isEqualTo("CANCELLED");
        expectRemainingCapacities(customer, clinicId, grooming, 1, 1);
    }

    @Test
    void pet_can_be_booked_again_in_the_time_slot_of_its_cancelled_appointment() {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 1, TUESDAY_MORNING);
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));
        var appointmentId = bookAppointment(customer, petId, clinicId, grooming, "2026-06-02T08:00");
        requestCancelOwnAppointment(customer, appointmentId).expectStatus().isOk();

        // when
        var response = requestBookAppointment(customer, petId, clinicId, grooming, "2026-06-02T08:00");

        // then
        response.expectStatus().isCreated().expectBody().jsonPath("$.state").isEqualTo("BOOKED");
    }

    @Test
    void customer_can_cancel_exactly_2_hours_before_the_time_slot() {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 1, TUESDAY_MORNING);
        var phoneNumber = uniquePhoneNumber();
        var customer = signedIn(signInCustomer(phoneNumber));
        var petId = addOwnPet(customer, dog("Vàng"));
        var appointmentId = bookAppointment(customer, petId, clinicId, grooming, "2026-06-02T08:00");
        clock.set(Instant.parse("2026-06-01T23:00:00Z")); // 06:00 in Vietnam

        // when
        var response = requestCancelOwnAppointment(signedIn(signInCustomer(phoneNumber)), appointmentId);

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.state").isEqualTo("CANCELLED");
    }

    /** From one second past 06:00 in Vietnam until after the Time Slot has started at 08:00. */
    @ParameterizedTest
    @ValueSource(strings = {"2026-06-01T23:00:01Z", "2026-06-02T00:59:59Z", "2026-06-02T01:10:00Z"})
    void customer_cannot_cancel_less_than_2_hours_before_the_time_slot(Instant now) {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 1, TUESDAY_MORNING);
        var phoneNumber = uniquePhoneNumber();
        var customer = signedIn(signInCustomer(phoneNumber));
        var petId = addOwnPet(customer, dog("Vàng"));
        var appointmentId = bookAppointment(customer, petId, clinicId, grooming, "2026-06-02T08:00");
        clock.set(now);
        var customerLater = signedIn(signInCustomer(phoneNumber));

        // when
        var response = requestCancelOwnAppointment(customerLater, appointmentId);

        // then
        expectRefused(response, 409, "cancellation-window-closed");
        clock.set(DEFAULT_NOW);
        customer.get()
                .uri(OWN_APPOINTMENTS + "/upcoming")
                .exchange()
                .expectBody()
                .jsonPath("$[0].state")
                .isEqualTo("BOOKED");
        expectRemainingCapacities(customer, clinicId, grooming, 0, 1);
    }

    @Test
    void customer_cannot_cancel_an_appointment_of_another_customer() {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 1, TUESDAY_MORNING);
        var customer = signedInAs("CUSTOMER");
        var appointmentId =
                bookAppointment(customer, addOwnPet(customer, dog("Vàng")), clinicId, grooming, "2026-06-02T08:00");
        var anotherCustomer = signedInAs("CUSTOMER");

        // when
        var response = requestCancelOwnAppointment(anotherCustomer, appointmentId);
        var unknown = requestCancelOwnAppointment(anotherCustomer, UUID.randomUUID());

        // then
        expectRefused(response, 404, "appointment-not-found");
        expectRefused(unknown, 404, "appointment-not-found");
        expectRemainingCapacities(customer, clinicId, grooming, 0, 1);
    }

    @Test
    void cancelled_appointment_cannot_be_cancelled_again_and_frees_one_place_only() {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 2, TUESDAY_MORNING);
        var customer = signedInAs("CUSTOMER");
        var appointmentId =
                bookAppointment(customer, addOwnPet(customer, dog("Vàng")), clinicId, grooming, "2026-06-02T08:00");
        bookAppointment(customer, addOwnPet(customer, dog("Mướp")), clinicId, grooming, "2026-06-02T08:00");
        requestCancelOwnAppointment(customer, appointmentId).expectStatus().isOk();

        // when
        var response = requestCancelOwnAppointment(customer, appointmentId);

        // then
        expectRefused(response, 409, "appointment-not-booked");
        expectRemainingCapacities(customer, clinicId, grooming, 1, 2);
    }

    @RepeatedTest(5)
    void appointment_cancelled_twice_at_once_frees_one_place_only() throws Exception {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 2, TUESDAY_MORNING);
        var customer = signedInAs("CUSTOMER");
        var appointmentId =
                bookAppointment(customer, addOwnPet(customer, dog("Vàng")), clinicId, grooming, "2026-06-02T08:00");
        bookAppointment(customer, addOwnPet(customer, dog("Mướp")), clinicId, grooming, "2026-06-02T08:00");
        Callable<String> cancelling = () -> stateOrCodeOf(requestCancelOwnAppointment(customer, appointmentId));

        // when
        var answers = atOnce(List.of(cancelling, cancelling));

        // then
        // The second is refused by the version when both read the Booked Appointment, otherwise by its state.
        assertThat(answers)
                .containsOnlyOnce("CANCELLED")
                .containsAnyOf("concurrent-modification", "appointment-not-booked");
        expectRemainingCapacities(customer, clinicId, grooming, 1, 2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void staff_cannot_cancel_as_a_customer(String role) {
        // given
        var staffMember = signedInAs(role);

        // when
        var response = requestCancelOwnAppointment(staffMember, UUID.randomUUID());

        // then
        expectForbidden(response);
    }
}
