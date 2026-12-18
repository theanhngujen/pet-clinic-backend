package vn.phsms.clinics;

import static vn.phsms.clinics.ClinicsApi.CLOSURE_DAYS;
import static vn.phsms.clinics.ClinicsApi.OPENING_HOURS;
import static vn.phsms.clinics.ClinicsApi.addClosureDay;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.openOn;
import static vn.phsms.clinics.ClinicsApi.requestAddClosureDay;
import static vn.phsms.clinics.ClinicsApi.requestRemoveClosureDay;
import static vn.phsms.clinics.ClinicsApi.requestSetOpeningHours;
import static vn.phsms.clinics.ClinicsApi.setOpeningHours;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;

import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;

class RestrictOpeningHoursAndClosureDaysToAdminsTest extends ApiTest {

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void non_admin_staff_member_is_forbidden_to_set_opening_hours_which_stay_unchanged(String role) {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        var version =
                setOpeningHours(admin, clinic.id(), clinic.version(), List.of(openOn("MONDAY", "08:00", "17:00")));
        var staffMember = asNewStaffMember(role);

        // when
        var response =
                requestSetOpeningHours(staffMember, clinic.id(), version, List.of(openOn("MONDAY", "06:00", "22:00")));

        // then
        expectForbidden(response);
        admin.get().uri(OPENING_HOURS, clinic.id()).exchange().expectBody().json("""
                        {"days": [{"dayOfWeek": "MONDAY", "opensAt": "08:00", "closesAt": "17:00"}]}
                        """);
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void non_admin_staff_member_is_forbidden_to_add_a_closure_day(String role) {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        var staffMember = asNewStaffMember(role);

        // when
        var response = requestAddClosureDay(staffMember, clinic.id(), "2027-01-01");

        // then
        expectForbidden(response);
        admin.get()
                .uri(CLOSURE_DAYS, clinic.id())
                .exchange()
                .expectBody()
                .jsonPath("$")
                .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void non_admin_staff_member_is_forbidden_to_remove_a_closure_day_which_stays(String role) {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        addClosureDay(admin, clinic.id(), "2027-01-01");
        var staffMember = asNewStaffMember(role);

        // when
        var response = requestRemoveClosureDay(staffMember, clinic.id(), "2027-01-01");

        // then
        expectForbidden(response);
        admin.get()
                .uri(CLOSURE_DAYS, clinic.id())
                .exchange()
                .expectBody()
                .jsonPath("$[*].date")
                .isEqualTo(List.of("2027-01-01"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void non_admin_staff_member_can_read_opening_hours_and_closure_days(String role) {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        setOpeningHours(admin, clinic.id(), clinic.version(), List.of(openOn("MONDAY", "08:00", "17:00")));
        addClosureDay(admin, clinic.id(), "2027-01-01");
        var staffMember = asNewStaffMember(role);

        // when
        var openingHours = staffMember.get().uri(OPENING_HOURS, clinic.id()).exchange();
        var closureDays = staffMember.get().uri(CLOSURE_DAYS, clinic.id()).exchange();

        // then
        openingHours
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.days[0].dayOfWeek")
                .isEqualTo("MONDAY");
        closureDays.expectStatus().isOk().expectBody().jsonPath("$[0].date").isEqualTo("2027-01-01");
    }

    private static void expectForbidden(ResponseSpec response) {
        response.expectStatus().isForbidden().expectBody().jsonPath("$.code").isEqualTo("access-denied");
    }
}
