package vn.phsms.clinics;

import static vn.phsms.clinics.ClinicsApi.CLOSURE_DAYS;
import static vn.phsms.clinics.ClinicsApi.addClosureDay;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.requestAddClosureDay;
import static vn.phsms.clinics.ClinicsApi.requestRemoveClosureDay;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import vn.phsms.support.ApiTest;

class ManageClosureDaysTest extends ApiTest {

    @Test
    void admin_adds_closure_days_and_lists_them_in_date_order() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        addClosureDay(admin, clinic.id(), "2027-02-08");

        // when
        var response = requestAddClosureDay(admin, clinic.id(), "2027-01-01");

        // then
        response.expectStatus().isCreated().expectBody().jsonPath("$.date").isEqualTo("2027-01-01");
        admin.get()
                .uri(CLOSURE_DAYS, clinic.id())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[*].date")
                .isEqualTo(List.of("2027-01-01", "2027-02-08"));
    }

    @Test
    void admin_removes_a_closure_day_and_it_is_no_longer_listed() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        addClosureDay(admin, clinic.id(), "2027-04-30");
        addClosureDay(admin, clinic.id(), "2027-05-01");

        // when
        var response = requestRemoveClosureDay(admin, clinic.id(), "2027-04-30");

        // then
        response.expectStatus().isNoContent();
        admin.get()
                .uri(CLOSURE_DAYS, clinic.id())
                .exchange()
                .expectBody()
                .jsonPath("$[*].date")
                .isEqualTo(List.of("2027-05-01"));
    }

    @Test
    void adding_a_date_that_is_already_a_closure_day_is_refused_as_duplicate() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        addClosureDay(admin, clinic.id(), "2027-09-02");

        // when
        var response = requestAddClosureDay(admin, clinic.id(), "2027-09-02");

        // then
        response.expectStatus().isEqualTo(409).expectBody().jsonPath("$.code").isEqualTo("duplicate-closure-day");
    }

    @Test
    void same_date_may_be_a_closure_day_of_two_clinics() {
        // given
        var admin = asFirstAdmin();
        var first = createClinic(admin, uniqueClinicName());
        var second = createClinic(admin, uniqueClinicName());
        addClosureDay(admin, first.id(), "2027-09-02");

        // when
        var response = requestAddClosureDay(admin, second.id(), "2027-09-02");

        // then
        response.expectStatus().isCreated();
    }

    @Test
    void removing_a_date_that_is_not_a_closure_day_answers_closure_day_not_found() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());

        // when
        var response = requestRemoveClosureDay(admin, clinic.id(), "2027-09-02");

        // then
        response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("closure-day-not-found");
    }

    @Test
    void adding_a_closure_day_to_an_unknown_clinic_answers_clinic_not_found() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = requestAddClosureDay(admin, UUID.randomUUID(), "2027-09-02");

        // then
        response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("clinic-not-found");
    }

    @Test
    void removing_a_closure_day_of_an_unknown_clinic_answers_clinic_not_found() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = requestRemoveClosureDay(admin, UUID.randomUUID(), "2027-09-02");

        // then
        response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("clinic-not-found");
    }
}
