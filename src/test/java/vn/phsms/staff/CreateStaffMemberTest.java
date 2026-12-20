package vn.phsms.staff;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.clinics.ClinicsApi.requestDeactivateClinic;
import static vn.phsms.staff.StaffApi.CURRENT_STAFF_MEMBER;
import static vn.phsms.staff.StaffApi.requestCreateStaffMember;

import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.phsms.support.ApiTest;

class CreateStaffMemberTest extends ApiTest {

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void admin_creates_a_staff_member_of_one_clinic_who_signs_in_and_sees_their_role_and_clinic(String role) {
        // given
        var admin = asFirstAdmin();
        var clinicId = createUniqueClinic();
        var username = "staff-" + UUID.randomUUID();

        // when
        var created = requestCreateStaffMember(admin, username, role, clinicId);

        // then
        var location = created.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.username")
                .isEqualTo(username)
                .jsonPath("$.role")
                .isEqualTo(role)
                .jsonPath("$.clinicId")
                .isEqualTo(clinicId.toString())
                .jsonPath("$.active")
                .isEqualTo(true)
                .returnResult()
                .getResponseHeaders()
                .getLocation();
        assertThat(location).isNotNull();
        admin.get()
                .uri(location)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.username")
                .isEqualTo(username)
                .jsonPath("$.clinicId")
                .isEqualTo(clinicId.toString());
        signedIn(signIn(username, "initial-password"))
                .get()
                .uri(CURRENT_STAFF_MEMBER)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.username")
                .isEqualTo(username)
                .jsonPath("$.role")
                .isEqualTo(role)
                .jsonPath("$.clinicId")
                .isEqualTo(clinicId.toString());
    }

    @Test
    void username_already_taken_is_refused_even_in_another_case() {
        // given
        var admin = asFirstAdmin();
        var clinicId = createUniqueClinic();
        var username = "staff-" + UUID.randomUUID();
        requestCreateStaffMember(admin, username, "VETERINARIAN", clinicId)
                .expectStatus()
                .isCreated();

        // when
        var response = requestCreateStaffMember(
                admin, " " + username.toUpperCase(Locale.ROOT) + " ", "CUSTOMER_SERVICE_STAFF", clinicId);

        // then
        response.expectStatus().isEqualTo(409).expectBody().jsonPath("$.code").isEqualTo("username-taken");
    }

    @Test
    void staff_member_of_an_unknown_clinic_is_refused_with_clinic_not_found() {
        // given
        var admin = asFirstAdmin();
        var unknownClinicId = UUID.randomUUID();

        // when
        var response = requestCreateStaffMember(admin, "staff-" + UUID.randomUUID(), "VETERINARIAN", unknownClinicId);

        // then
        response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("clinic-not-found");
    }

    @Test
    void staff_member_of_a_deactivated_clinic_is_refused_with_clinic_deactivated() {
        // given
        var admin = asFirstAdmin();
        var clinicId = createUniqueClinic();
        requestDeactivateClinic(admin, clinicId).expectStatus().isOk();

        // when
        var response = requestCreateStaffMember(admin, "staff-" + UUID.randomUUID(), "VETERINARIAN", clinicId);

        // then
        response.expectStatus().isEqualTo(409).expectBody().jsonPath("$.code").isEqualTo("clinic-deactivated");
    }

    @Test
    void admin_account_cannot_be_created_as_staff_member_of_a_clinic() {
        // given
        var admin = asFirstAdmin();
        var clinicId = createUniqueClinic();

        // when
        var response = requestCreateStaffMember(admin, "staff-" + UUID.randomUUID(), "ADMIN", clinicId);

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("role-not-assignable");
    }
}
