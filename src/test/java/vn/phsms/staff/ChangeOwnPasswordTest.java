package vn.phsms.staff;

import static java.util.Collections.nCopies;
import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.staff.StaffApi.requestChangeOwnPassword;

import java.util.ArrayList;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.phsms.support.ApiTest;

class ChangeOwnPasswordTest extends ApiTest {

    private static final String NEW_PASSWORD = "a-brand-new-password";

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void staff_member_signs_in_with_the_password_they_chose_and_no_longer_with_the_old_one(String role) {
        // given
        var staffMember = createStaffMember(role);
        var signedIn = signedIn(signIn(staffMember.username(), staffMember.password()));

        // when
        var response = requestChangeOwnPassword(signedIn, staffMember.password(), NEW_PASSWORD);

        // then
        response.expectStatus().isNoContent();
        expectRefused(requestSignIn(api, staffMember.username(), staffMember.password()), 401, "invalid-credentials");
        requestSignIn(api, staffMember.username(), NEW_PASSWORD).expectStatus().isOk();
    }

    /** Every test signs in as the first Admin, so their password is changed back. */
    @Test
    void admin_changes_their_own_password() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = requestChangeOwnPassword(admin, FIRST_ADMIN_PASSWORD, NEW_PASSWORD);

        // then
        response.expectStatus().isNoContent();
        var oldPassword = requestSignIn(api, FIRST_ADMIN_USERNAME, FIRST_ADMIN_PASSWORD);
        var newPassword = requestSignIn(api, FIRST_ADMIN_USERNAME, NEW_PASSWORD);
        requestChangeOwnPassword(admin, NEW_PASSWORD, FIRST_ADMIN_PASSWORD)
                .expectStatus()
                .isNoContent();
        expectRefused(oldPassword, 401, "invalid-credentials");
        newPassword.expectStatus().isOk();
    }

    @Test
    void wrong_current_password_is_refused_and_the_password_keeps_working() {
        // given
        var staffMember = createStaffMember("VETERINARIAN");
        var signedIn = signedIn(signIn(staffMember.username(), staffMember.password()));

        // when
        var response = requestChangeOwnPassword(signedIn, "not-the-password", NEW_PASSWORD);

        // then
        expectRefused(response, 400, "wrong-current-password");
        requestSignIn(api, staffMember.username(), staffMember.password())
                .expectStatus()
                .isOk();
    }

    @Test
    void new_password_shorter_than_8_characters_is_refused() {
        // given
        var staffMember = createStaffMember("VETERINARIAN");
        var signedIn = signedIn(signIn(staffMember.username(), staffMember.password()));

        // when
        var response = requestChangeOwnPassword(signedIn, staffMember.password(), "short");

        // then
        expectInvalid(response, "newPassword");
    }

    /** Whoever holds a stolen access token cannot find out the password with it. */
    @Test
    void right_current_password_is_refused_after_ten_wrong_ones() {
        // given
        var staffMember = createStaffMember("VETERINARIAN");
        var signedIn = signedIn(signIn(staffMember.username(), staffMember.password()));
        for (var attempt = 0; attempt < 10; attempt++) {
            expectRefused(
                    requestChangeOwnPassword(signedIn, "not-the-password", NEW_PASSWORD),
                    400,
                    "wrong-current-password");
        }

        // when
        var response = requestChangeOwnPassword(signedIn, staffMember.password(), NEW_PASSWORD);

        // then
        expectRefused(response, 429, "too-many-password-attempts");
    }

    @RepeatedTest(value = 5, failureThreshold = 1)
    void only_the_first_of_several_changes_made_at_once_finds_the_current_password_right() throws Exception {
        // given
        var staffMember = createStaffMember("VETERINARIAN");
        var signedIn = signedIn(signIn(staffMember.username(), staffMember.password()));
        var requests = new ArrayList<Callable<String>>(
                nCopies(4, () -> statusOf(requestChangeOwnPassword(signedIn, staffMember.password(), NEW_PASSWORD))));

        // when
        var statuses = atOnce(requests);

        // then
        assertThat(statuses)
                .containsExactlyInAnyOrder("204 NO_CONTENT", "400 BAD_REQUEST", "400 BAD_REQUEST", "400 BAD_REQUEST");
    }
}
