package vn.phsms.staff;

import static vn.phsms.staff.StaffApi.CURRENT_STAFF_MEMBER;
import static vn.phsms.staff.StaffApi.requestMoveStaffMember;

import org.junit.jupiter.api.Test;
import vn.phsms.support.ApiTest;

class MoveStaffMemberTest extends ApiTest {

    @Test
    void moved_staff_member_sees_the_new_clinic_on_their_next_request() {
        // given
        var admin = asFirstAdmin();
        var veterinarian = createStaffMember("VETERINARIAN");
        var signedInVeterinarian = signedIn(signIn(veterinarian.username(), veterinarian.password()));
        var otherClinicId = createUniqueClinic();

        // when
        var response = requestMoveStaffMember(admin, veterinarian.id(), otherClinicId, veterinarian.version());

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.clinicId").isEqualTo(otherClinicId.toString());
        signedInVeterinarian
                .get()
                .uri(CURRENT_STAFF_MEMBER)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.clinicId")
                .isEqualTo(otherClinicId.toString());
    }

    @Test
    void move_based_on_an_outdated_version_of_a_staff_member_is_refused_as_concurrent_modification() {
        // given
        var admin = asFirstAdmin();
        var staffMember = createStaffMember("CUSTOMER_SERVICE_STAFF");
        requestMoveStaffMember(admin, staffMember.id(), createUniqueClinic(), staffMember.version())
                .expectStatus()
                .isOk();

        // when
        var response = requestMoveStaffMember(admin, staffMember.id(), createUniqueClinic(), staffMember.version());

        // then
        response.expectStatus().isEqualTo(409).expectBody().jsonPath("$.code").isEqualTo("concurrent-modification");
    }

    @Test
    void staff_member_cannot_be_moved_to_a_deactivated_clinic() {
        // given
        var admin = asFirstAdmin();
        var staffMember = createStaffMember("VETERINARIAN");
        var deactivatedClinicId = createUniqueClinic();
        admin.post()
                .uri("/api/v1/clinics/{id}/deactivate", deactivatedClinicId)
                .exchange()
                .expectStatus()
                .isOk();

        // when
        var response = requestMoveStaffMember(admin, staffMember.id(), deactivatedClinicId, staffMember.version());

        // then
        response.expectStatus().isEqualTo(409).expectBody().jsonPath("$.code").isEqualTo("clinic-deactivated");
    }
}
