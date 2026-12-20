package vn.phsms.scheduling;

import static vn.phsms.catalog.CatalogApi.createServiceCategory;
import static vn.phsms.catalog.CatalogApi.uniqueServiceCategoryName;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.scheduling.SchedulingApi.TUESDAY_MORNING;
import static vn.phsms.scheduling.SchedulingApi.createBookableClinic;
import static vn.phsms.scheduling.SchedulingApi.requestBookAppointment;
import static vn.phsms.scheduling.SchedulingApi.requestTimeSlots;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;
import vn.phsms.support.ApiTest;

/** Every test starts at 09:00 in Vietnam on Monday 1 June 2026; the Clinics open on Tuesday 2 June. */
class BookAppointmentTest extends ApiTest {

    @Test
    void booking_an_available_time_slot_answers_the_booked_appointment_and_takes_one_place() {
        // given
        var admin = asFirstAdmin();
        var categoryName = uniqueServiceCategoryName();
        var vaccination = createServiceCategory(admin, categoryName).id();
        var clinicId = createBookableClinic(admin, vaccination, 3, TUESDAY_MORNING);
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));

        // when
        var response = requestBookAppointment(
                customer,
                Map.of(
                        "petId", petId,
                        "clinicId", clinicId,
                        "serviceCategoryId", vaccination,
                        "startsAt", "2026-06-02T08:30",
                        "note", "Sợ kim tiêm"));

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.id")
                .isNotEmpty()
                .jsonPath("$.state")
                .isEqualTo("BOOKED")
                .jsonPath("$.startsAt")
                .isEqualTo("2026-06-02T08:30")
                .jsonPath("$.note")
                .isEqualTo("Sợ kim tiêm")
                .jsonPath("$.petId")
                .isEqualTo(petId.toString())
                .jsonPath("$.petName")
                .isEqualTo("Vàng")
                .jsonPath("$.clinicId")
                .isEqualTo(clinicId.toString())
                .jsonPath("$.serviceCategoryId")
                .isEqualTo(vaccination.toString())
                .jsonPath("$.serviceCategoryName")
                .isEqualTo(categoryName);
        requestTimeSlots(customer, clinicId, "2026-06-02", vaccination)
                .expectStatus()
                .isOk()
                .expectBody()
                .json("""
                        [
                          {"startsAt": "2026-06-02T08:00", "remainingCapacity": 3},
                          {"startsAt": "2026-06-02T08:30", "remainingCapacity": 2}
                        ]
                        """, JsonCompareMode.STRICT);
    }

    @Test
    void note_may_be_left_out_or_take_500_characters_but_no_more() {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 3, TUESDAY_MORNING);
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));
        Map<String, Object> atEight = Map.of(
                "petId", petId, "clinicId", clinicId, "serviceCategoryId", grooming, "startsAt", "2026-06-02T08:00");
        Map<String, Object> atHalfPastEight = Map.of(
                "petId", petId,
                "clinicId", clinicId,
                "serviceCategoryId", grooming,
                "startsAt", "2026-06-02T08:30",
                "note", "ă".repeat(500));
        Map<String, Object> tooLong = Map.of(
                "petId", petId,
                "clinicId", clinicId,
                "serviceCategoryId", grooming,
                "startsAt", "2026-06-02T08:00",
                "note", "ă".repeat(501));

        // when
        var refused = requestBookAppointment(customer, tooLong);
        var withoutNote = requestBookAppointment(customer, atEight);
        var longestNote = requestBookAppointment(customer, atHalfPastEight);

        // then
        refused.expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("validation-failed")
                .jsonPath("$.errors[0].field")
                .isEqualTo("note");
        withoutNote.expectStatus().isCreated().expectBody().jsonPath("$.note").isEmpty();
        longestNote.expectStatus().isCreated().expectBody().jsonPath("$.note").isEqualTo("ă".repeat(500));
    }

    /** A Time Slot is local time in Vietnam: one sent in UTC would otherwise be booked seven hours off. */
    @ParameterizedTest
    @ValueSource(strings = {"2026-06-02T08:00Z", "2026-06-02T08:00:00Z", "2026-06-02T08:00+07:00", "2026-06-02"})
    void start_that_is_not_a_local_date_and_time_is_refused(String startsAt) {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 3, TUESDAY_MORNING);
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));

        // when
        var response = requestBookAppointment(customer, petId, clinicId, grooming, startsAt);

        // then
        expectRefused(response, 400, "malformed-request");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void staff_cannot_book_as_a_customer(String role) {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 3, TUESDAY_MORNING);
        var petId = addOwnPet(signedInAs("CUSTOMER"), dog("Vàng"));

        // when
        var response = requestBookAppointment(signedInAs(role), petId, clinicId, grooming, "2026-06-02T08:00");

        // then
        expectForbidden(response);
    }
}
