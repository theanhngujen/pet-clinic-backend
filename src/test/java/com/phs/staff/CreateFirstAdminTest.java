package com.phs.staff;

import static com.phs.staff.StaffApi.CURRENT_STAFF_MEMBER;

import com.phs.support.ApiTest;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CreateFirstAdminTest extends ApiTest {

    @Test
    void application_started_with_first_admin_configuration_has_that_admin() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = admin.get().uri(CURRENT_STAFF_MEMBER).exchange();

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.username")
                .isEqualTo(FIRST_ADMIN_USERNAME)
                .jsonPath("$.role")
                .isEqualTo("ADMIN");
    }

    @Test
    void restarting_with_another_first_admin_configuration_creates_no_second_admin() {
        // given
        var otherFirstAdmin = Map.of(
                "PHS_FIRST_ADMIN_USERNAME", "second-admin",
                "PHS_FIRST_ADMIN_PASSWORD", "second-admin-password");

        // when
        try (var restarted = startAnotherInstance(otherFirstAdmin)) {

            // then
            requestSignIn(restarted.api(), "second-admin", "second-admin-password")
                    .expectStatus()
                    .isUnauthorized()
                    .expectBody()
                    .jsonPath("$.code")
                    .isEqualTo("invalid-credentials");
            requestSignIn(restarted.api(), FIRST_ADMIN_USERNAME, FIRST_ADMIN_PASSWORD)
                    .expectStatus()
                    .isOk();
        }
    }

    @Test
    void restarting_with_a_new_password_for_the_first_admin_keeps_the_original_password() {
        // given
        var sameAdminWithNewPassword = Map.of(
                "PHS_FIRST_ADMIN_USERNAME",
                FIRST_ADMIN_USERNAME,
                "PHS_FIRST_ADMIN_PASSWORD",
                "a-new-password-from-configuration");

        // when
        try (var restarted = startAnotherInstance(sameAdminWithNewPassword)) {

            // then
            requestSignIn(restarted.api(), FIRST_ADMIN_USERNAME, "a-new-password-from-configuration")
                    .expectStatus()
                    .isUnauthorized();
            requestSignIn(restarted.api(), FIRST_ADMIN_USERNAME, FIRST_ADMIN_PASSWORD)
                    .expectStatus()
                    .isOk();
        }
    }
}
