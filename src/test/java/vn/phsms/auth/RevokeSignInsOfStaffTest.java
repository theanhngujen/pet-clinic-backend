package vn.phsms.auth;

import static java.util.Collections.nCopies;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static vn.phsms.auth.AuthApi.requestStaffRefresh;
import static vn.phsms.auth.AuthApi.staffRefreshTokenOrNone;
import static vn.phsms.auth.AuthApi.staffTokensIn;
import static vn.phsms.staff.StaffApi.requestDeactivateStaffMember;
import static vn.phsms.staff.StaffApi.requestResetStaffPassword;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.transaction.support.TransactionTemplate;
import vn.phsms.staff.StaffPasswordReset;

/** Sign-Ins are revoked shortly after the response to the Admin, so the tests wait for it. */
class RevokeSignInsOfStaffTest extends WithSignIns {

    private static final String NEW_PASSWORD = "a-brand-new-password";

    private RestTestClient admin;
    private NewStaffMember staffMember;

    @BeforeEach
    void createVeterinarian() {
        admin = asFirstAdmin();
        staffMember = createStaffMember("VETERINARIAN");
    }

    @Test
    void password_reset_revokes_the_staff_members_sign_ins_on_every_device_and_nobody_elses() {
        // given
        var device = signInStaffMemberOnDevice(staffMember);
        var otherDevice = signInStaffMemberOnDevice(staffMember);
        var somebodyElse = signInStaffMemberOnDevice(createStaffMember("VETERINARIAN"));
        clock.advance(Duration.ofSeconds(1));

        // when
        resetPassword();

        // then
        awaitRevoked(device.refreshToken());
        expectRefused(requestStaffRefresh(api, otherDevice.refreshToken()), 401, "invalid-refresh-token");
        requestStaffRefresh(api, somebodyElse.refreshToken()).expectStatus().isOk();
    }

    @Test
    void sign_in_with_the_new_password_stays_alive_when_the_ones_before_the_reset_are_revoked() {
        // given
        var before = signInStaffMemberOnDevice(staffMember);
        clock.advance(Duration.ofSeconds(1));

        // when
        resetPassword();
        var after = staffTokensIn(requestSignIn(api, staffMember.username(), NEW_PASSWORD));

        // then
        awaitRevoked(before.refreshToken());
        requestStaffRefresh(api, after.refreshToken()).expectStatus().isOk();
    }

    /** Published by the test: the API cannot be made to deliver an event late, or twice. */
    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void password_reset_that_arrives_late_and_twice_leaves_a_sign_in_with_the_new_password_alive(
            CapturedOutput log,
            @Autowired ApplicationEventPublisher events,
            @Autowired TransactionTemplate transaction) {
        // given
        var before = signInStaffMemberOnDevice(staffMember);
        clock.advance(Duration.ofSeconds(1));
        var reset = new StaffPasswordReset(staffMember.id(), clock.instant());
        var after = signInStaffMemberOnDevice(staffMember);
        clock.advance(Duration.ofMinutes(1));

        // when
        transaction.executeWithoutResult(_ -> events.publishEvent(reset));
        awaitRevoked(before.refreshToken());
        transaction.executeWithoutResult(_ -> events.publishEvent(reset));

        // then
        await().untilAsserted(() -> assertThat(log)
                .contains("Revoked 1 Sign-Ins of staff member " + staffMember.id())
                .contains("Revoked 0 Sign-Ins of staff member " + staffMember.id()));
        requestStaffRefresh(api, after.refreshToken()).expectStatus().isOk();
    }

    /** A refresh is refused to a deactivated staff member anyway, so only the log shows that nothing is left alive. */
    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void deactivation_revokes_the_staff_members_sign_ins_on_every_device(CapturedOutput log) {
        // given
        signInStaffMemberOnDevice(staffMember);
        signInStaffMemberOnDevice(staffMember);

        // when
        requestDeactivateStaffMember(admin, staffMember.id()).expectStatus().isOk();

        // then
        await().untilAsserted(() -> assertThat(log).contains("Revoked 2 Sign-Ins of staff member " + staffMember.id()));
    }

    @RepeatedTest(value = 5, failureThreshold = 1)
    void refreshes_sent_at_the_same_time_as_a_password_reset_leave_no_sign_in_alive() throws Exception {
        // given
        var device = signInStaffMemberOnDevice(staffMember);
        clock.advance(Duration.ofSeconds(1));
        var requests = new ArrayList<Callable<String>>(
                nCopies(8, () -> staffRefreshTokenOrNone(requestStaffRefresh(api, device.refreshToken()))));
        requests.add(() -> {
            resetPassword();
            return "";
        });

        // when
        var refreshTokens = atOnce(requests);

        // then
        awaitRevoked(device.refreshToken());
        expectNoneWorks(refreshTokens, refreshToken -> requestStaffRefresh(api, refreshToken));
    }

    /**
     * The sign-ins begin at different moments around the reset. The clock runs meanwhile, as the real one does, since a
     * Sign-In is told from the reset by when it began.
     */
    @RepeatedTest(value = 5, failureThreshold = 1)
    void sign_ins_with_the_old_password_while_it_is_reset_are_not_left_alive() throws Exception {
        // given
        var before = signInStaffMemberOnDevice(staffMember);
        clock.advance(Duration.ofSeconds(1));
        var requests = new ArrayList<Callable<String>>();
        for (var delay = 0; delay < 12; delay++) {
            var startsAfter = Duration.ofMillis(delay * 15L);
            requests.add(() -> {
                Thread.sleep(startsAfter);
                return staffRefreshTokenOrNone(requestSignIn(api, staffMember.username(), staffMember.password()));
            });
        }
        requests.add(() -> {
            Thread.sleep(60);
            resetPassword();
            return "";
        });

        // when
        var refreshTokens = whileTimePasses(() -> atOnce(requests));

        // then
        awaitRevoked(before.refreshToken());
        expectNoneWorks(refreshTokens, refreshToken -> requestStaffRefresh(api, refreshToken));
    }

    /** Runs the clock at the speed of the real one during these requests. */
    private List<String> whileTimePasses(Callable<List<String>> requests) throws Exception {
        var start = clock.instant();
        var startNanos = System.nanoTime();
        var done = new AtomicBoolean();
        try (var ticking = Executors.newSingleThreadExecutor()) {
            ticking.execute(() -> {
                while (!done.get()) {
                    clock.set(start.plusNanos(System.nanoTime() - startNanos));
                    Thread.onSpinWait();
                }
            });
            try {
                return requests.call();
            } finally {
                done.set(true);
            }
        }
    }

    private void resetPassword() {
        requestResetStaffPassword(admin, staffMember.id(), NEW_PASSWORD)
                .expectStatus()
                .isNoContent();
    }

    /** The clock stands still, so refreshing again and again never counts as a late reuse. */
    private void awaitRevoked(String refreshToken) {
        await().untilAsserted(
                        () -> expectRefused(requestStaffRefresh(api, refreshToken), 401, "invalid-refresh-token"));
    }
}
