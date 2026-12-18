package vn.phsms.staff;

import static vn.phsms.staff.StaffApi.CURRENT_STAFF_MEMBER;
import static vn.phsms.staff.StaffApi.requestDeactivateStaffMember;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import vn.phsms.support.ApiTest;

class DeactivateStaffMemberTest extends ApiTest {

    @Test
    void deactivated_staff_member_cannot_sign_in() {
        // given
        var admin = asFirstAdmin();
        var veterinarian = createStaffMember("VETERINARIAN");

        // when
        var response = requestDeactivateStaffMember(admin, veterinarian.id());

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.active").isEqualTo(false);
        requestSignIn(api, veterinarian.username(), veterinarian.password())
                .expectStatus()
                .isUnauthorized()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("invalid-credentials");
    }

    @Test
    void access_token_of_a_deactivated_staff_member_stops_working() {
        // given
        var admin = asFirstAdmin();
        var customerServiceStaff = createStaffMember("CUSTOMER_SERVICE_STAFF");
        var signedInStaff = signedIn(signIn(customerServiceStaff.username(), customerServiceStaff.password()));

        // when
        requestDeactivateStaffMember(admin, customerServiceStaff.id())
                .expectStatus()
                .isOk();

        // then
        signedInStaff
                .get()
                .uri(CURRENT_STAFF_MEMBER)
                .exchange()
                .expectStatus()
                .isUnauthorized()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("unauthenticated");
    }

    @Test
    void admin_cannot_be_deactivated_as_staff_member_of_a_clinic() {
        // given
        var admin = asFirstAdmin();
        var adminId = admin.get()
                .uri(CURRENT_STAFF_MEMBER)
                .exchange()
                .expectStatus()
                .isOk()
                .returnResult(Identified.class)
                .getResponseBody()
                .id();

        // when
        var response = requestDeactivateStaffMember(admin, adminId);

        // then
        response.expectStatus().isEqualTo(409).expectBody().jsonPath("$.code").isEqualTo("staff-member-is-admin");
        admin.get().uri(CURRENT_STAFF_MEMBER).exchange().expectStatus().isOk();
    }

    /** The id of a staff member. */
    private record Identified(UUID id) {}
}
