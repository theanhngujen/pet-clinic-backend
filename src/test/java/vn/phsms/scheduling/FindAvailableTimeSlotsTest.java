package vn.phsms.scheduling;

import static vn.phsms.catalog.CatalogApi.requestDeactivateServiceCategory;
import static vn.phsms.clinics.ClinicsApi.addClosureDay;
import static vn.phsms.clinics.ClinicsApi.openOn;
import static vn.phsms.clinics.ClinicsApi.requestDeactivateClinic;
import static vn.phsms.scheduling.SchedulingApi.createBookableClinic;
import static vn.phsms.scheduling.SchedulingApi.requestTimeSlots;

import java.time.DayOfWeek;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;

/** Every test starts at 09:00 in Vietnam on Monday 1 June 2026. */
class FindAvailableTimeSlotsTest extends ApiTest {

    private static final List<Map<String, String>> EVERY_DAY = Stream.of(DayOfWeek.values())
            .map(day -> openOn(day.name(), "08:00", "10:30"))
            .toList();

    @Test
    void open_day_offers_half_hour_time_slots_covering_the_opening_hours_with_remaining_capacity() {
        // given
        var admin = asFirstAdmin();
        var vaccination = createUniqueServiceCategory();
        var clinicId = createBookableClinic(admin, vaccination, 3, List.of(openOn("TUESDAY", "08:00", "10:00")));

        // when
        var response = requestTimeSlots(admin, clinicId, "2026-06-02", vaccination);

        // then
        response.expectStatus().isOk().expectBody().json("""
                        [
                          {"startsAt": "2026-06-02T08:00", "remainingCapacity": 3},
                          {"startsAt": "2026-06-02T08:30", "remainingCapacity": 3},
                          {"startsAt": "2026-06-02T09:00", "remainingCapacity": 3},
                          {"startsAt": "2026-06-02T09:30", "remainingCapacity": 3}
                        ]
                        """, JsonCompareMode.STRICT);
    }

    @Test
    void closed_day_of_the_week_offers_no_time_slots() {
        // given
        var admin = asFirstAdmin();
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(admin, grooming, 2, List.of(openOn("TUESDAY", "08:00", "10:00")));

        // when
        var response = requestTimeSlots(admin, clinicId, "2026-06-03", grooming);

        // then
        expectNoTimeSlots(response);
    }

    @Test
    void closure_day_offers_no_time_slots() {
        // given
        var admin = asFirstAdmin();
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(admin, grooming, 2, EVERY_DAY);
        addClosureDay(admin, clinicId, "2026-06-02");

        // when
        var closureDay = requestTimeSlots(admin, clinicId, "2026-06-02", grooming);
        var nextDay = requestTimeSlots(admin, clinicId, "2026-06-03", grooming);

        // then
        expectNoTimeSlots(closureDay);
        expectStartsWith(nextDay, "2026-06-03T08:00");
    }

    @Test
    void deactivated_clinic_offers_no_time_slots() {
        // given
        var admin = asFirstAdmin();
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(admin, grooming, 2, EVERY_DAY);
        requestDeactivateClinic(admin, clinicId).expectStatus().isOk();

        // when
        var response = requestTimeSlots(admin, clinicId, "2026-06-02", grooming);

        // then
        expectNoTimeSlots(response);
    }

    @Test
    void service_category_with_zero_or_no_slot_capacity_offers_no_time_slots() {
        // given
        var admin = asFirstAdmin();
        var zeroCapacity = createUniqueServiceCategory();
        var capacityNeverSet = createUniqueServiceCategory();
        var clinicId = createBookableClinic(admin, zeroCapacity, 0, EVERY_DAY);

        // when
        var zero = requestTimeSlots(admin, clinicId, "2026-06-02", zeroCapacity);
        var neverSet = requestTimeSlots(admin, clinicId, "2026-06-02", capacityNeverSet);

        // then
        expectNoTimeSlots(zero);
        expectNoTimeSlots(neverSet);
    }

    @Test
    void deactivated_service_category_offers_no_time_slots() {
        // given
        var admin = asFirstAdmin();
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(admin, grooming, 2, EVERY_DAY);
        requestDeactivateServiceCategory(admin, grooming).expectStatus().isOk();

        // when
        var response = requestTimeSlots(admin, clinicId, "2026-06-02", grooming);

        // then
        expectNoTimeSlots(response);
    }

    @Test
    void time_slots_that_have_already_started_are_not_offered() {
        // given
        var admin = asFirstAdmin();
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(admin, grooming, 2, EVERY_DAY);

        // when
        var today = requestTimeSlots(admin, clinicId, "2026-06-01", grooming);
        var yesterday = requestTimeSlots(admin, clinicId, "2026-05-31", grooming);

        // then
        expectStarts(today, "2026-06-01T09:30", "2026-06-01T10:00");
        expectNoTimeSlots(yesterday);
    }

    @Test
    void time_slots_are_offered_up_to_60_days_after_today() {
        // given
        var admin = asFirstAdmin();
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(admin, grooming, 2, EVERY_DAY);

        // when
        var sixtyDaysAhead = requestTimeSlots(admin, clinicId, "2026-07-31", grooming);
        var sixtyOneDaysAhead = requestTimeSlots(admin, clinicId, "2026-08-01", grooming);

        // then
        expectStartsWith(sixtyDaysAhead, "2026-07-31T08:00");
        expectNoTimeSlots(sixtyOneDaysAhead);
    }

    @Test
    void date_far_beyond_what_the_database_can_store_as_a_time_offers_no_time_slots() {
        // given
        var admin = asFirstAdmin();
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(admin, grooming, 2, EVERY_DAY);

        // when
        var response = requestTimeSlots(admin, clinicId, "+300000-01-01", grooming);

        // then
        expectNoTimeSlots(response);
    }

    @Test
    void today_is_the_date_in_vietnam_even_while_it_is_still_yesterday_in_utc() {
        // given
        var admin = asFirstAdmin();
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(admin, grooming, 2, EVERY_DAY);
        clock.set(Instant.parse("2026-06-01T17:30:00Z"));

        // when
        var response = requestTimeSlots(asFirstAdmin(), clinicId, "2026-08-01", grooming);

        // then
        expectStartsWith(response, "2026-08-01T08:00");
    }

    @Test
    void unknown_clinic_or_service_category_is_answered_as_not_found() {
        // given
        var admin = asFirstAdmin();
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(admin, grooming, 2, EVERY_DAY);

        // when
        var unknownClinic = requestTimeSlots(admin, UUID.randomUUID(), "2026-06-02", grooming);
        var unknownCategory = requestTimeSlots(admin, clinicId, "2026-06-02", UUID.randomUUID());

        // then
        unknownClinic
                .expectStatus()
                .isNotFound()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("clinic-not-found");
        unknownCategory
                .expectStatus()
                .isNotFound()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("service-category-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF", "CUSTOMER"})
    void customer_and_staff_of_another_clinic_can_read_time_slots(String role) {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 2, EVERY_DAY);
        var reader = signedInAs(role);

        // when
        var response = requestTimeSlots(reader, clinicId, "2026-06-02", grooming);

        // then
        expectStartsWith(response, "2026-06-02T08:00");
    }

    @Test
    void date_that_is_not_written_as_year_month_day_is_refused() {
        // given
        var admin = asFirstAdmin();
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(admin, grooming, 2, EVERY_DAY);

        // when
        var response = requestTimeSlots(admin, clinicId, "02/06/26", grooming);

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("invalid-request");
    }

    private static void expectNoTimeSlots(ResponseSpec response) {
        response.expectStatus().isOk().expectBody().jsonPath("$").isEmpty();
    }

    /** Fails the test unless exactly the Time Slots with these starts are offered, in this order. */
    private static void expectStarts(ResponseSpec response, String... starts) {
        response.expectStatus().isOk().expectBody().jsonPath("$[*].startsAt").isEqualTo(List.of(starts));
    }

    /** Fails the test unless Time Slots are offered and the first one starts then. */
    private static void expectStartsWith(ResponseSpec response, String start) {
        response.expectStatus().isOk().expectBody().jsonPath("$[0].startsAt").isEqualTo(start);
    }
}
