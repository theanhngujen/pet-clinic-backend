package vn.phsms.clinics;

import static vn.phsms.clinics.ClinicsApi.OPENING_HOURS;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.openOn;
import static vn.phsms.clinics.ClinicsApi.requestSetOpeningHours;
import static vn.phsms.clinics.ClinicsApi.setOpeningHours;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import vn.phsms.support.ApiTest;

class SetOpeningHoursTest extends ApiTest {

    @Test
    void admin_sets_opening_hours_for_each_day_of_the_week_and_reads_them_back() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());

        // when
        var response = requestSetOpeningHours(
                admin,
                clinic.id(),
                clinic.version(),
                List.of(
                        openOn("SUNDAY", "09:00", "12:00"),
                        openOn("MONDAY", "08:00", "17:30"),
                        openOn("TUESDAY", "08:00", "17:30"),
                        openOn("WEDNESDAY", "08:00", "17:30"),
                        openOn("THURSDAY", "08:00", "17:30"),
                        openOn("FRIDAY", "08:00", "20:00"),
                        openOn("SATURDAY", "07:30", "12:00")));

        // then
        response.expectStatus().isOk();
        admin.get()
                .uri(OPENING_HOURS, clinic.id())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .json("""
                        {"days": [
                          {"dayOfWeek": "MONDAY", "opensAt": "08:00", "closesAt": "17:30"},
                          {"dayOfWeek": "TUESDAY", "opensAt": "08:00", "closesAt": "17:30"},
                          {"dayOfWeek": "WEDNESDAY", "opensAt": "08:00", "closesAt": "17:30"},
                          {"dayOfWeek": "THURSDAY", "opensAt": "08:00", "closesAt": "17:30"},
                          {"dayOfWeek": "FRIDAY", "opensAt": "08:00", "closesAt": "20:00"},
                          {"dayOfWeek": "SATURDAY", "opensAt": "07:30", "closesAt": "12:00"},
                          {"dayOfWeek": "SUNDAY", "opensAt": "09:00", "closesAt": "12:00"}
                        ]}
                        """)
                .jsonPath("$.days[*].dayOfWeek")
                .isEqualTo(List.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"));
    }

    @Test
    void day_of_the_week_left_out_of_the_opening_hours_is_closed() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        var version = setOpeningHours(
                admin,
                clinic.id(),
                clinic.version(),
                List.of(openOn("SATURDAY", "08:00", "12:00"), openOn("SUNDAY", "08:00", "12:00")));

        // when
        var response =
                requestSetOpeningHours(admin, clinic.id(), version, List.of(openOn("SATURDAY", "08:00", "12:00")));

        // then
        response.expectStatus().isOk();
        admin.get().uri(OPENING_HOURS, clinic.id()).exchange().expectBody().json("""
                        {"days": [{"dayOfWeek": "SATURDAY", "opensAt": "08:00", "closesAt": "12:00"}]}
                        """);
    }

    @ParameterizedTest
    @CsvSource({"17:00, 08:00", "08:00, 08:00"})
    void opening_hours_that_do_not_end_after_they_start_are_rejected_and_left_unchanged(
            String opensAt, String closesAt) {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        var version =
                setOpeningHours(admin, clinic.id(), clinic.version(), List.of(openOn("MONDAY", "08:00", "17:00")));

        // when
        var response = requestSetOpeningHours(
                admin,
                clinic.id(),
                version,
                List.of(openOn("MONDAY", "08:00", "17:00"), openOn("TUESDAY", opensAt, closesAt)));

        // then
        response.expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("opening-hours-end-before-start");
        admin.get().uri(OPENING_HOURS, clinic.id()).exchange().expectBody().json("""
                        {"days": [{"dayOfWeek": "MONDAY", "opensAt": "08:00", "closesAt": "17:00"}]}
                        """);
    }

    @ParameterizedTest
    @CsvSource({"08:15, 17:00", "08:00, 17:45"})
    void opening_hours_that_do_not_start_and_end_on_the_half_hour_are_rejected(String opensAt, String closesAt) {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());

        // when
        var response = requestSetOpeningHours(
                admin, clinic.id(), clinic.version(), List.of(openOn("MONDAY", opensAt, closesAt)));

        // then
        response.expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("opening-hours-not-on-half-hour");
    }

    @Test
    void opening_hours_naming_the_same_day_twice_are_rejected() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());

        // when
        var response = requestSetOpeningHours(
                admin,
                clinic.id(),
                clinic.version(),
                List.of(openOn("MONDAY", "08:00", "12:00"), openOn("MONDAY", "13:00", "17:00")));

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("duplicate-day-of-week");
    }

    @Test
    void opening_hours_based_on_an_outdated_version_of_the_clinic_are_refused_as_concurrent_modification() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        setOpeningHours(admin, clinic.id(), clinic.version(), List.of(openOn("MONDAY", "08:00", "17:00")));

        // when
        var response = requestSetOpeningHours(
                admin, clinic.id(), clinic.version(), List.of(openOn("MONDAY", "09:00", "17:00")));

        // then
        response.expectStatus().isEqualTo(409).expectBody().jsonPath("$.code").isEqualTo("concurrent-modification");
    }

    @Test
    void opening_hours_of_an_unknown_clinic_answer_clinic_not_found() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = requestSetOpeningHours(admin, UUID.randomUUID(), 0, List.of(openOn("MONDAY", "08:00", "17:00")));

        // then
        response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("clinic-not-found");
    }

    @Test
    void new_clinic_is_closed_every_day_until_its_opening_hours_are_set() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());

        // when
        var response = admin.get().uri(OPENING_HOURS, clinic.id()).exchange();

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.days").isEmpty();
    }
}
