package vn.phsms.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.catalog.CatalogApi.requestDeactivateServiceCategory;
import static vn.phsms.clinics.ClinicsApi.addClosureDay;
import static vn.phsms.clinics.ClinicsApi.openOn;
import static vn.phsms.clinics.ClinicsApi.requestDeactivateClinic;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.scheduling.SchedulingApi.TUESDAY_MORNING;
import static vn.phsms.scheduling.SchedulingApi.createBookableClinic;
import static vn.phsms.scheduling.SchedulingApi.expectRefused;
import static vn.phsms.scheduling.SchedulingApi.requestBookAppointment;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import vn.phsms.support.ApiTest;

/** Every test starts at 09:00 in Vietnam on Monday 1 June 2026. */
class BookOnlyOfferedTimeSlotsTest extends ApiTest {

    /** Open from 08:00 to 10:00 every day but Sunday. */
    private static final List<Map<String, String>> MONDAY_TO_SATURDAY = Stream.of(DayOfWeek.values())
            .filter(day -> day != DayOfWeek.SUNDAY)
            .map(day -> openOn(day.name(), "08:00", "10:00"))
            .toList();

    @ParameterizedTest
    @CsvSource(textBlock = """
            2026-06-03T07:30,    Opening Hours
            2026-06-03T10:00,    Opening Hours
            2026-06-07T08:00,    Opening Hours
            2026-06-02T08:00,    Closure Day
            2026-06-03T08:15,    half hour
            2026-06-03T08:00:30, half hour
            2026-06-01T08:30,    already started
            2026-06-01T09:00,    already started
            2026-08-01T08:00,    60 days
            """)
    void time_slot_that_is_not_offered_is_refused_with_the_reason(String startsAt, String reason) {
        // given
        var admin = asFirstAdmin();
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(admin, grooming, 2, MONDAY_TO_SATURDAY);
        addClosureDay(admin, clinicId, "2026-06-02");
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));

        // when
        var response = requestBookAppointment(customer, petId, clinicId, grooming, startsAt);

        // then
        response.expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("time-slot-not-offered")
                .jsonPath("$.detail")
                .value(detail -> assertThat(detail).asString().contains(reason));
    }

    @ParameterizedTest
    @CsvSource({"2026-06-01T09:30", "2026-06-03T08:00", "2026-06-03T09:30", "2026-07-31T08:00"})
    void first_and_last_time_slots_that_are_offered_can_be_booked(String startsAt) {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 2, MONDAY_TO_SATURDAY);
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));

        // when
        var response = requestBookAppointment(customer, petId, clinicId, grooming, startsAt);

        // then
        response.expectStatus().isCreated();
    }

    @Test
    void service_category_without_slot_capacity_at_the_clinic_is_not_offered() {
        // given
        var zeroCapacity = createUniqueServiceCategory();
        var capacityNeverSet = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), zeroCapacity, 0, TUESDAY_MORNING);
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));

        // when
        var zero = requestBookAppointment(customer, petId, clinicId, zeroCapacity, "2026-06-02T08:00");
        var neverSet = requestBookAppointment(customer, petId, clinicId, capacityNeverSet, "2026-06-02T08:00");

        // then
        expectRefused(zero, 422, "time-slot-not-offered");
        expectRefused(neverSet, 422, "time-slot-not-offered");
    }

    @Test
    void deactivated_clinic_or_service_category_cannot_be_booked() {
        // given
        var admin = asFirstAdmin();
        var grooming = createUniqueServiceCategory();
        var deactivatedCategory = createUniqueServiceCategory();
        var deactivatedClinicId = createBookableClinic(admin, grooming, 2, TUESDAY_MORNING);
        var clinicId = createBookableClinic(admin, deactivatedCategory, 2, TUESDAY_MORNING);
        requestDeactivateClinic(admin, deactivatedClinicId).expectStatus().isOk();
        requestDeactivateServiceCategory(admin, deactivatedCategory)
                .expectStatus()
                .isOk();
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));

        // when
        var clinic = requestBookAppointment(customer, petId, deactivatedClinicId, grooming, "2026-06-02T08:00");
        var category = requestBookAppointment(customer, petId, clinicId, deactivatedCategory, "2026-06-02T08:00");

        // then
        expectRefused(clinic, 409, "clinic-deactivated");
        expectRefused(category, 409, "service-category-deactivated");
    }

    @Test
    void booking_at_an_unknown_clinic_or_for_an_unknown_service_category_is_answered_as_not_found() {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 2, TUESDAY_MORNING);
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));

        // when
        var clinic = requestBookAppointment(customer, petId, UUID.randomUUID(), grooming, "2026-06-02T08:00");
        var category = requestBookAppointment(customer, petId, clinicId, UUID.randomUUID(), "2026-06-02T08:00");

        // then
        expectRefused(clinic, 404, "clinic-not-found");
        expectRefused(category, 404, "service-category-not-found");
    }
}
