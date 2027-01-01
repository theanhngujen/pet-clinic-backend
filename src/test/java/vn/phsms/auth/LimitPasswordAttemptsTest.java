package vn.phsms.auth;

import static java.util.Collections.frequency;
import static java.util.Collections.nCopies;
import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.staff.StaffApi.requestChangeOwnPassword;
import static vn.phsms.staff.StaffApi.requestResetStaffPassword;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.AnotherInstance;
import vn.phsms.support.ApiTest;

class LimitPasswordAttemptsTest extends ApiTest {

    private static final String WRONG_PASSWORD = "not-the-password";

    @Test
    void right_password_is_refused_after_ten_wrong_ones_until_fifteen_minutes_after_the_first() {
        // given
        var staffMember = createStaffMember("VETERINARIAN");
        giveWrongPasswords(api, staffMember.username(), 1);
        clock.advance(Duration.ofMinutes(5));
        giveWrongPasswords(api, staffMember.username(), 9);

        // when
        var atOnce = requestSignIn(api, staffMember.username(), staffMember.password());
        clock.advance(Duration.ofMinutes(10).minusSeconds(1));
        var tooEarly = requestSignIn(api, staffMember.username(), staffMember.password());
        clock.advance(Duration.ofSeconds(1));
        var later = requestSignIn(api, staffMember.username(), staffMember.password());

        // then
        expectRefused(atOnce, 429, "too-many-password-attempts");
        expectRefused(tooEarly, 429, "too-many-password-attempts");
        later.expectStatus().isOk();
    }

    @Test
    void username_nobody_has_is_limited_alike_however_it_is_written() {
        // given
        var username = "nobody-" + UUID.randomUUID();
        giveWrongPasswords(api, username, 10);

        // when
        var response = requestSignIn(api, " " + username.toUpperCase(Locale.ROOT), WRONG_PASSWORD);

        // then
        expectRefused(response, 429, "too-many-password-attempts");
    }

    @Test
    void successful_sign_in_forgets_the_wrong_passwords_before_it() {
        // given
        var staffMember = createStaffMember("VETERINARIAN");
        giveWrongPasswords(api, staffMember.username(), 9);
        signIn(staffMember.username(), staffMember.password());
        giveWrongPasswords(api, staffMember.username(), 9);

        // when
        var response = requestSignIn(api, staffMember.username(), staffMember.password());

        // then
        response.expectStatus().isOk();
    }

    @Test
    void staff_member_who_tried_too_often_signs_in_with_the_password_an_admin_gives_them() {
        // given
        var staffMember = createStaffMember("VETERINARIAN");
        giveWrongPasswords(api, staffMember.username(), 10);

        // when
        requestResetStaffPassword(asFirstAdmin(), staffMember.id(), "a-brand-new-password")
                .expectStatus()
                .isNoContent();

        // then
        requestSignIn(api, staffMember.username(), "a-brand-new-password")
                .expectStatus()
                .isOk();
    }

    @Test
    void signed_in_staff_member_replaces_their_password_while_others_guess_it_and_signs_in_with_the_new_one() {
        // given
        var staffMember = createStaffMember("VETERINARIAN");
        var signedIn = signedIn(signIn(staffMember.username(), staffMember.password()));
        giveWrongPasswords(api, staffMember.username(), 10);

        // when
        var response = requestChangeOwnPassword(signedIn, staffMember.password(), "a-brand-new-password");

        // then
        response.expectStatus().isNoContent();
        requestSignIn(api, staffMember.username(), "a-brand-new-password")
                .expectStatus()
                .isOk();
    }

    /** Behind a proxy, as on the server, so that requests come from several addresses. */
    @Test
    void wrong_passwords_from_one_address_block_no_other_until_all_together_are_fifty() {
        // given
        var staffMember = createStaffMember("VETERINARIAN");
        try (var server = startAnotherInstance(Map.of("server.forward-headers-strategy", "native"))) {
            giveWrongPasswords(from("203.0.113.1", server), staffMember.username(), 10);

            // when
            var sameAddress =
                    requestSignIn(from("203.0.113.1", server), staffMember.username(), staffMember.password());
            var otherAddress =
                    requestSignIn(from("203.0.113.2", server), staffMember.username(), staffMember.password());
            for (var address = 3; address <= 7; address++) {
                giveWrongPasswords(from("203.0.113." + address, server), staffMember.username(), 10);
            }
            var afterFifty = requestSignIn(from("203.0.113.8", server), staffMember.username(), staffMember.password());

            // then
            expectRefused(sameAddress, 429, "too-many-password-attempts");
            otherAddress.expectStatus().isOk();
            expectRefused(afterFifty, 429, "too-many-password-attempts");
        }
    }

    @RepeatedTest(value = 5, failureThreshold = 1)
    void only_ten_of_several_passwords_tried_at_once_are_checked() throws Exception {
        // given
        var staffMember = createStaffMember("VETERINARIAN");
        var requests = new ArrayList<Callable<String>>(
                nCopies(16, () -> codeOf(requestSignIn(api, staffMember.username(), WRONG_PASSWORD))));

        // when
        var codes = atOnce(requests);

        // then
        assertThat(frequency(codes, "invalid-credentials")).isEqualTo(10);
        assertThat(frequency(codes, "too-many-password-attempts")).isEqualTo(6);
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void refused_sign_ins_are_logged_with_the_address_but_without_what_was_typed(CapturedOutput log) {
        // given
        var staffMember = createStaffMember("VETERINARIAN");
        var unknownUsername = "nobody-" + UUID.randomUUID();

        // when
        giveWrongPasswords(api, staffMember.username(), 1);
        giveWrongPasswords(api, unknownUsername, 1);

        // then
        assertThat(log)
                .contains("Refused a sign-in from 127.0.0.1 as staff member " + staffMember.id())
                .contains("Refused a sign-in from 127.0.0.1 with an unknown username")
                .doesNotContain(unknownUsername)
                .doesNotContain(WRONG_PASSWORD);
    }

    private static void giveWrongPasswords(RestTestClient client, String username, int times) {
        for (var attempt = 0; attempt < times; attempt++) {
            expectRefused(requestSignIn(client, username, WRONG_PASSWORD), 401, "invalid-credentials");
        }
    }

    private static RestTestClient from(String address, AnotherInstance server) {
        return server.api().mutate().defaultHeader("X-Forwarded-For", address).build();
    }
}
