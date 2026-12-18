package vn.phsms.staff;

import static vn.phsms.staff.StaffApi.requestResetStaffPassword;

import org.junit.jupiter.api.Test;
import vn.phsms.support.ApiTest;

class ResetStaffPasswordTest extends ApiTest {

    @Test
    void staff_member_signs_in_with_the_reset_password_and_no_longer_with_the_old_one() {
        // given
        var admin = asFirstAdmin();
        var veterinarian = createStaffMember("VETERINARIAN");

        // when
        var response = requestResetStaffPassword(admin, veterinarian.id(), "a-brand-new-password");

        // then
        response.expectStatus().isNoContent();
        requestSignIn(api, veterinarian.username(), veterinarian.password())
                .expectStatus()
                .isUnauthorized()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("invalid-credentials");
        requestSignIn(api, veterinarian.username(), "a-brand-new-password")
                .expectStatus()
                .isOk();
    }

    @Test
    void reset_password_shorter_than_8_characters_is_refused() {
        // given
        var admin = asFirstAdmin();
        var customerServiceStaff = createStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var response = requestResetStaffPassword(admin, customerServiceStaff.id(), "short");

        // then
        response.expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("validation-failed")
                .jsonPath("$.errors[0].field")
                .isEqualTo("password");
        requestSignIn(api, customerServiceStaff.username(), customerServiceStaff.password())
                .expectStatus()
                .isOk();
    }
}
