package vn.phsms.scheduling;

import static vn.phsms.catalog.CatalogApi.createServiceCategory;
import static vn.phsms.catalog.CatalogApi.uniqueServiceCategoryName;
import static vn.phsms.clinics.ClinicsApi.requestDeactivateClinic;
import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.CustomersApi.currentCustomerId;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.scheduling.SchedulingApi.TUESDAY_MORNING;
import static vn.phsms.scheduling.SchedulingApi.bookAppointment;
import static vn.phsms.scheduling.SchedulingApi.bookAtFrontDesk;
import static vn.phsms.scheduling.SchedulingApi.createBookableClinic;
import static vn.phsms.scheduling.SchedulingApi.requestCancelAppointment;
import static vn.phsms.scheduling.SchedulingApi.requestCancelOwnAppointment;
import static vn.phsms.scheduling.SchedulingApi.requestDailySchedule;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** Every test starts at 09:00 in Vietnam on Monday 1 June 2026; the Clinic opens every Tuesday morning. */
class ReadDailyScheduleTest extends ApiTest {

    private String groomingName;
    private UUID grooming;
    private UUID clinicId;
    private RestTestClient staffMember;
    private UUID customerId;
    private UUID petId;

    @BeforeEach
    void openClinicWithCustomer() {
        groomingName = uniqueServiceCategoryName();
        grooming = createServiceCategory(asFirstAdmin(), groomingName).id();
        clinicId = createBookableClinic(asFirstAdmin(), grooming, 3, TUESDAY_MORNING);
        staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        customerId = createCustomer(staffMember, "Nguyễn Thị Hoa", uniquePhoneNumber());
        petId = addPetOfCustomer(staffMember, customerId, dog("Vàng"));
    }

    @Test
    void schedule_groups_the_appointments_of_the_date_by_time_slot_earliest_first() {
        // given
        var secondPetId = addPetOfCustomer(staffMember, customerId, dog("Đốm"));
        var halfPastEight = bookAtFrontDesk(staffMember, clinicId, petId, grooming, "2026-06-02T08:30");
        var firstAtEight = bookAtFrontDesk(staffMember, clinicId, petId, grooming, "2026-06-02T08:00");
        clock.advance(Duration.ofMinutes(1));
        var secondAtEight = bookAtFrontDesk(staffMember, clinicId, secondPetId, grooming, "2026-06-02T08:00");
        bookAtFrontDesk(staffMember, clinicId, petId, grooming, "2026-06-09T08:00");

        // when
        var response = requestDailySchedule(staffMember, clinicId, "2026-06-02");

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .json(
                        """
                        [
                          {"startsAt": "2026-06-02T08:00", "appointments": [%s, %s]},
                          {"startsAt": "2026-06-02T08:30", "appointments": [%s]}
                        ]
                        """.formatted(
                                        bookedAppointment(firstAtEight, "2026-06-02T08:00", petId, "Vàng"),
                                        bookedAppointment(secondAtEight, "2026-06-02T08:00", secondPetId, "Đốm"),
                                        bookedAppointment(halfPastEight, "2026-06-02T08:30", petId, "Vàng")),
                        JsonCompareMode.STRICT);
    }

    @Test
    void schedule_shows_cancelled_appointments_with_the_reason_staff_gave() {
        // given
        var customer = signedInAs("CUSTOMER");
        var cancelledByCustomer =
                bookAppointment(customer, addOwnPet(customer, dog("Mướp")), clinicId, grooming, "2026-06-02T08:00");
        requestCancelOwnAppointment(customer, cancelledByCustomer)
                .expectStatus()
                .isOk();
        var cancelledByStaff = bookAtFrontDesk(staffMember, clinicId, petId, grooming, "2026-06-02T08:30");

        // when
        requestCancelAppointment(staffMember, cancelledByStaff, "Khách gọi điện báo bận")
                .expectStatus()
                .isOk();
        var response = requestDailySchedule(staffMember, clinicId, "2026-06-02");

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[0].appointments[0].id")
                .isEqualTo(cancelledByCustomer.toString())
                .jsonPath("$[0].appointments[0].state")
                .isEqualTo("CANCELLED")
                .jsonPath("$[0].appointments[0].cancellationReason")
                .isEmpty()
                .jsonPath("$[1].appointments[0].id")
                .isEqualTo(cancelledByStaff.toString())
                .jsonPath("$[1].appointments[0].state")
                .isEqualTo("CANCELLED")
                .jsonPath("$[1].appointments[0].cancellationReason")
                .isEqualTo("Khách gọi điện báo bận");
    }

    @Test
    void customer_who_has_not_given_a_name_is_shown_by_their_id() {
        // given
        var customer = signedInAs("CUSTOMER");
        var namelessId = currentCustomerId(customer);
        bookAppointment(customer, addOwnPet(customer, dog("Mướp")), clinicId, grooming, "2026-06-02T08:00");

        // when
        var response = requestDailySchedule(staffMember, clinicId, "2026-06-02");

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[0].appointments[0].customerId")
                .isEqualTo(namelessId.toString())
                .jsonPath("$[0].appointments[0].customerName")
                .isEmpty();
    }

    @Test
    void veterinarian_reads_the_schedule_of_their_clinic_also_for_a_past_date() {
        // given
        var appointmentId = bookAtFrontDesk(staffMember, clinicId, petId, grooming, "2026-06-02T08:00");
        clock.set(Instant.parse("2026-06-10T02:00:00Z"));
        var veterinarian = asNewStaffMember("VETERINARIAN", clinicId);

        // when
        var response = requestDailySchedule(veterinarian, clinicId, "2026-06-02");

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[0].appointments[0].id")
                .isEqualTo(appointmentId.toString());
    }

    @Test
    void schedule_of_a_date_without_appointments_is_empty() {
        // given
        bookAtFrontDesk(staffMember, clinicId, petId, grooming, "2026-06-02T08:00");

        // when
        var response = requestDailySchedule(staffMember, clinicId, "2026-06-03");

        // then
        response.expectStatus().isOk().expectBody().json("[]", JsonCompareMode.STRICT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN"})
    void staff_cannot_read_the_schedule_of_another_clinic(String role) {
        // given
        var staffOfAnotherClinic = asNewStaffMember(role);

        // when
        var response = requestDailySchedule(staffOfAnotherClinic, clinicId, "2026-06-02");

        // then
        expectRefused(response, 403, "not-your-clinic");
    }

    @Test
    void admin_reads_the_schedule_of_every_clinic_as_its_staff_do() {
        // given
        var otherClinicId = createBookableClinic(asFirstAdmin(), grooming, 3, TUESDAY_MORNING);
        var staffOfOtherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF", otherClinicId);
        bookAtFrontDesk(staffMember, clinicId, petId, grooming, "2026-06-02T08:00");
        bookAtFrontDesk(staffOfOtherClinic, otherClinicId, petId, grooming, "2026-06-02T08:30");

        // when
        var response = requestDailySchedule(asFirstAdmin(), clinicId, "2026-06-02");
        var otherResponse = requestDailySchedule(asFirstAdmin(), otherClinicId, "2026-06-02");

        // then
        expectSameRecords(response, requestDailySchedule(staffMember, clinicId, "2026-06-02"));
        expectSameRecords(otherResponse, requestDailySchedule(staffOfOtherClinic, otherClinicId, "2026-06-02"));
    }

    @Test
    void admin_reads_the_schedule_of_a_deactivated_clinic() {
        // given
        var appointmentId = bookAtFrontDesk(staffMember, clinicId, petId, grooming, "2026-06-02T08:00");
        requestDeactivateClinic(asFirstAdmin(), clinicId).expectStatus().isOk();

        // when
        var response = requestDailySchedule(asFirstAdmin(), clinicId, "2026-06-02");

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[0].appointments[0].id")
                .isEqualTo(appointmentId.toString());
    }

    @Test
    void schedule_of_an_unknown_clinic_is_not_found_for_an_admin() {
        // given
        var unknownClinicId = UUID.randomUUID();

        // when
        var response = requestDailySchedule(asFirstAdmin(), unknownClinicId, "2026-06-02");

        // then
        expectRefused(response, 404, "clinic-not-found");
    }

    @Test
    void customer_cannot_read_the_schedule_of_a_clinic() {
        // given
        var customer = signedInAs("CUSTOMER");

        // when
        var response = requestDailySchedule(customer, clinicId, "2026-06-02");

        // then
        expectForbidden(response);
    }

    /** An Appointment without a note of the Customer every test starts with, as the schedule shows it. */
    private String bookedAppointment(UUID id, String startsAt, UUID bookedPetId, String petName) {
        return """
                {
                  "id": "%s", "state": "BOOKED", "startsAt": "%s",
                  "customerId": "%s", "customerName": "Nguyễn Thị Hoa", "petId": "%s", "petName": "%s",
                  "serviceCategoryId": "%s", "serviceCategoryName": "%s", "note": null, "cancellationReason": null
                }
                """.formatted(id, startsAt, customerId, bookedPetId, petName, grooming, groomingName);
    }
}
