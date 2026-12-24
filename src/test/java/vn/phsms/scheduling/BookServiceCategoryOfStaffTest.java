package vn.phsms.scheduling;

import static vn.phsms.catalog.CatalogApi.createServiceCategory;
import static vn.phsms.catalog.CatalogApi.createServiceCategoryBookedByStaffOnly;
import static vn.phsms.catalog.CatalogApi.leaveBookingToStaff;
import static vn.phsms.catalog.CatalogApi.requestDeactivateServiceCategory;
import static vn.phsms.catalog.CatalogApi.uniqueServiceCategoryName;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.scheduling.SchedulingApi.OWN_APPOINTMENTS;
import static vn.phsms.scheduling.SchedulingApi.TUESDAY_MORNING;
import static vn.phsms.scheduling.SchedulingApi.bookAppointment;
import static vn.phsms.scheduling.SchedulingApi.createBookableClinic;
import static vn.phsms.scheduling.SchedulingApi.expectRemainingCapacities;
import static vn.phsms.scheduling.SchedulingApi.requestBookAppointment;
import static vn.phsms.scheduling.SchedulingApi.requestBookAtFrontDesk;
import static vn.phsms.scheduling.SchedulingApi.requestCancelOwnAppointment;
import static vn.phsms.scheduling.SchedulingApi.requestTimeSlots;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.phsms.support.ApiTest;

/** Every test starts at 09:00 in Vietnam on Monday 1 June 2026; the Clinics open on Tuesday 2 June. */
class BookServiceCategoryOfStaffTest extends ApiTest {

    /** On Wednesday 3 June the Clinic is closed, so without the refusal the list would be empty. */
    @ParameterizedTest
    @ValueSource(strings = {"2026-06-02", "2026-06-03"})
    void customer_cannot_read_the_time_slots_of_a_service_category_only_staff_book(String date) {
        // given
        var admin = asFirstAdmin();
        var surgery = createServiceCategoryBookedByStaffOnly(admin);
        var clinicId = createBookableClinic(admin, surgery, 1, TUESDAY_MORNING);
        var customer = signedInAs("CUSTOMER");

        // when
        var response = requestTimeSlots(customer, clinicId, date, surgery);

        // then
        expectRefused(response, 409, "service-category-booked-by-staff-only");
    }

    @Test
    void customer_cannot_book_a_service_category_only_staff_book() {
        // given
        var admin = asFirstAdmin();
        var surgery = createServiceCategoryBookedByStaffOnly(admin);
        var clinicId = createBookableClinic(admin, surgery, 1, TUESDAY_MORNING);
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));

        // when
        var response = requestBookAppointment(customer, petId, clinicId, surgery, "2026-06-02T08:00");

        // then
        expectRefused(response, 409, "service-category-booked-by-staff-only");
        expectRemainingCapacities(admin, clinicId, surgery, 1, 1);
    }

    @Test
    void front_desk_reads_the_time_slots_and_books_for_a_customer() {
        // given
        var admin = asFirstAdmin();
        var surgery = createServiceCategoryBookedByStaffOnly(admin);
        var clinicId = createBookableClinic(admin, surgery, 1, TUESDAY_MORNING);
        var staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        var petId = addOwnPet(signedInAs("CUSTOMER"), dog("Vàng"));
        expectRemainingCapacities(staffMember, clinicId, surgery, 1, 1);

        // when
        var response = requestBookAtFrontDesk(staffMember, clinicId, petId, surgery, "2026-06-02T08:00");

        // then
        response.expectStatus().isCreated().expectBody().jsonPath("$.state").isEqualTo("BOOKED");
        expectRemainingCapacities(staffMember, clinicId, surgery, 0, 1);
    }

    @Test
    void appointment_booked_before_stays_booked_and_its_customer_can_cancel_it() {
        // given
        var admin = asFirstAdmin();
        var category = createServiceCategory(admin, uniqueServiceCategoryName());
        var clinicId = createBookableClinic(admin, category.id(), 1, TUESDAY_MORNING);
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));
        var appointmentId = bookAppointment(customer, petId, clinicId, category.id(), "2026-06-02T08:00");
        leaveBookingToStaff(admin, category);
        customer.get()
                .uri(OWN_APPOINTMENTS + "/upcoming")
                .exchange()
                .expectBody()
                .jsonPath("$[*].state")
                .isEqualTo(List.of("BOOKED"));

        // when
        var response = requestCancelOwnAppointment(customer, appointmentId);

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.state").isEqualTo("CANCELLED");
        expectRemainingCapacities(admin, clinicId, category.id(), 1, 1);
    }

    /** Phoning the Clinic would not help, so it is refused as any deactivated Service Category. */
    @Test
    void deactivated_service_category_offers_customers_no_time_slots_and_is_refused_as_deactivated() {
        // given
        var admin = asFirstAdmin();
        var surgery = createServiceCategoryBookedByStaffOnly(admin);
        var clinicId = createBookableClinic(admin, surgery, 1, TUESDAY_MORNING);
        requestDeactivateServiceCategory(admin, surgery).expectStatus().isOk();
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));

        // when
        var timeSlots = requestTimeSlots(customer, clinicId, "2026-06-02", surgery);
        var booked = requestBookAppointment(customer, petId, clinicId, surgery, "2026-06-02T08:00");

        // then
        timeSlots.expectStatus().isOk().expectBody().json("[]");
        expectRefused(booked, 409, "service-category-deactivated");
    }
}
