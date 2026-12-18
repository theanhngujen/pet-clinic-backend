package vn.phsms.clinics;

import static vn.phsms.clinics.ClinicsApi.CLINIC;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.requestCreateClinic;
import static vn.phsms.clinics.ClinicsApi.requestDeactivateClinic;
import static vn.phsms.clinics.ClinicsApi.requestEditClinic;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;

class RestrictClinicChangesToAdminsTest extends ApiTest {

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void non_admin_staff_member_is_forbidden_to_create_a_clinic(String role) {
        // given
        var staffMember = asStaffMemberWithRole(role);

        // when
        var response = requestCreateClinic(staffMember, uniqueClinicName());

        // then
        expectForbidden(response);
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void non_admin_staff_member_is_forbidden_to_edit_a_clinic_which_stays_unchanged(String role) {
        // given
        var admin = asFirstAdmin();
        var name = uniqueClinicName();
        var clinic = createClinic(admin, name);
        var staffMember = asStaffMemberWithRole(role);

        // when
        var response = requestEditClinic(staffMember, clinic.id(), uniqueClinicName(), clinic.version());

        // then
        expectForbidden(response);
        admin.get()
                .uri(CLINIC, clinic.id())
                .exchange()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo(name);
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void non_admin_staff_member_is_forbidden_to_deactivate_a_clinic_which_stays_active(String role) {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        var staffMember = asStaffMemberWithRole(role);

        // when
        var response = requestDeactivateClinic(staffMember, clinic.id());

        // then
        expectForbidden(response);
        admin.get()
                .uri(CLINIC, clinic.id())
                .exchange()
                .expectBody()
                .jsonPath("$.active")
                .isEqualTo(true);
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void non_admin_staff_member_can_read_a_clinic(String role) {
        // given
        var clinic = createClinic(asFirstAdmin(), uniqueClinicName());
        var staffMember = asStaffMemberWithRole(role);

        // when
        var response = staffMember.get().uri(CLINIC, clinic.id()).exchange();

        // then
        response.expectStatus().isOk();
    }

    private static void expectForbidden(ResponseSpec response) {
        response.expectStatus().isForbidden().expectBody().jsonPath("$.code").isEqualTo("access-denied");
    }
}
