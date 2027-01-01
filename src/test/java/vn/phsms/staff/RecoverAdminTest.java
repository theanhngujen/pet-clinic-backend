package vn.phsms.staff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static vn.phsms.auth.AuthApi.requestStaffRefresh;
import static vn.phsms.auth.AuthApi.staffRefreshTokenOrNone;
import static vn.phsms.staff.StaffApi.requestChangeOwnPassword;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import vn.phsms.support.AnotherInstance;
import vn.phsms.support.ApiTest;

/** The recovered Admin is the first Admin, as whom every test signs in, so they get their own password back. */
class RecoverAdminTest extends ApiTest {

    private final String recoveryPassword = "recovery-" + UUID.randomUUID();

    @AfterEach
    void giveTheFirstAdminTheirPasswordBack() {
        if (requestSignIn(api, FIRST_ADMIN_USERNAME, recoveryPassword)
                .returnResult(String.class)
                .getStatus()
                .is2xxSuccessful()) {
            var admin = signedIn(signIn(FIRST_ADMIN_USERNAME, recoveryPassword));
            requestChangeOwnPassword(admin, recoveryPassword, FIRST_ADMIN_PASSWORD)
                    .expectStatus()
                    .isNoContent();
        }
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void restarting_with_a_recovery_password_gives_it_to_the_admin_and_ends_their_sign_ins(CapturedOutput log) {
        // given
        var before = staffRefreshTokenOrNone(requestSignIn(api, FIRST_ADMIN_USERNAME, FIRST_ADMIN_PASSWORD));

        // when
        try (var restarted = startWithRecoveryPassword(recoveryPassword)) {

            // then
            requestSignIn(restarted.api(), FIRST_ADMIN_USERNAME, recoveryPassword)
                    .expectStatus()
                    .isOk();
            expectRefused(
                    requestSignIn(restarted.api(), FIRST_ADMIN_USERNAME, FIRST_ADMIN_PASSWORD),
                    401,
                    "invalid-credentials");
            assertThat(log)
                    .contains("their username is " + FIRST_ADMIN_USERNAME)
                    .doesNotContain(recoveryPassword);
            await().untilAsserted(() -> expectRefused(requestStaffRefresh(api, before), 401, "invalid-refresh-token"));
        }
    }

    @Test
    void restarting_again_with_the_same_recovery_password_keeps_the_one_the_admin_chose_since() {
        // given
        try (var restarted = startWithRecoveryPassword(recoveryPassword)) {
            requestChangeOwnPassword(
                            signedInTo(restarted, FIRST_ADMIN_USERNAME, recoveryPassword),
                            recoveryPassword,
                            FIRST_ADMIN_PASSWORD)
                    .expectStatus()
                    .isNoContent();
        }

        // when
        try (var restartedAgain = startWithRecoveryPassword(recoveryPassword)) {

            // then
            requestSignIn(restartedAgain.api(), FIRST_ADMIN_USERNAME, FIRST_ADMIN_PASSWORD)
                    .expectStatus()
                    .isOk();
            expectRefused(
                    requestSignIn(restartedAgain.api(), FIRST_ADMIN_USERNAME, recoveryPassword),
                    401,
                    "invalid-credentials");
        }
    }

    @Test
    void application_does_not_start_with_a_recovery_password_shorter_than_8_characters() {
        // when
        assertThatThrownBy(() -> startWithRecoveryPassword("short"))
                // then
                .rootCause()
                .hasMessageContaining("between 8 and 128 characters");
    }

    private static AnotherInstance startWithRecoveryPassword(String password) {
        return startAnotherInstance(Map.of("PHSMS_ADMIN_RECOVERY_PASSWORD", password));
    }
}
