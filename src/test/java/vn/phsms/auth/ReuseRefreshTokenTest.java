package vn.phsms.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.auth.AuthApi.customerTokensIn;
import static vn.phsms.auth.AuthApi.requestCustomerRefresh;
import static vn.phsms.auth.AuthApi.requestStaffRefresh;
import static vn.phsms.auth.AuthApi.staffTokensIn;
import static vn.phsms.customers.CustomersApi.CURRENT_CUSTOMER;

import java.time.Duration;
import java.util.Collections;
import java.util.HashSet;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import vn.phsms.auth.AuthApi.Tokens;

class ReuseRefreshTokenTest extends WithSignIns {

    @Test
    void refresh_token_used_again_within_30_seconds_answers_a_new_pair_and_every_pair_keeps_working() {
        // given
        var signedIn = signInNewCustomerOnDevice();
        var first = customerTokensIn(requestCustomerRefresh(api, signedIn.refreshToken()));
        clock.advance(Duration.ofSeconds(30));

        // when
        var second = customerTokensIn(requestCustomerRefresh(api, signedIn.refreshToken()));

        // then
        assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());
        for (var pair : new Tokens[] {first, second}) {
            signedIn(pair.accessToken())
                    .get()
                    .uri(CURRENT_CUSTOMER)
                    .exchange()
                    .expectStatus()
                    .isOk();
            requestCustomerRefresh(api, pair.refreshToken()).expectStatus().isOk();
        }
    }

    @Test
    void using_a_refresh_token_again_does_not_prolong_its_30_seconds() {
        // given
        var signedIn = signInNewCustomerOnDevice();
        customerTokensIn(requestCustomerRefresh(api, signedIn.refreshToken()));
        clock.advance(Duration.ofSeconds(20));
        customerTokensIn(requestCustomerRefresh(api, signedIn.refreshToken()));
        clock.advance(Duration.ofSeconds(11));

        // when
        var response = requestCustomerRefresh(api, signedIn.refreshToken());

        // then
        expectRefused(response, 401, "invalid-refresh-token");
    }

    @Test
    void refreshes_sent_at_once_with_the_same_token_all_succeed() throws Exception {
        // given
        var signedIn = signInNewCustomerOnDevice();
        Callable<String> refresh = () -> customerTokensIn(requestCustomerRefresh(api, signedIn.refreshToken()))
                .refreshToken();

        // when
        var refreshTokens = atOnce(Collections.nCopies(8, refresh));

        // then
        assertThat(new HashSet<>(refreshTokens)).hasSize(8);
        for (var refreshToken : refreshTokens) {
            requestCustomerRefresh(api, refreshToken).expectStatus().isOk();
        }
    }

    @Test
    void customers_refresh_token_used_again_later_revokes_their_sign_ins_on_every_device() {
        // given
        var phoneNumber = uniquePhoneNumber();
        var stolen = signInCustomerOnDevice(phoneNumber);
        var otherDevice = signInCustomerOnDevice(phoneNumber);
        var otherCustomer = signInNewCustomerOnDevice();
        var refreshed = customerTokensIn(requestCustomerRefresh(api, stolen.refreshToken()));
        clock.advance(Duration.ofSeconds(31));

        // when
        var response = requestCustomerRefresh(api, stolen.refreshToken());

        // then
        expectRefused(response, 401, "invalid-refresh-token");
        expectRefused(requestCustomerRefresh(api, refreshed.refreshToken()), 401, "invalid-refresh-token");
        expectRefused(requestCustomerRefresh(api, otherDevice.refreshToken()), 401, "invalid-refresh-token");
        requestCustomerRefresh(api, otherCustomer.refreshToken()).expectStatus().isOk();
    }

    @Test
    void staff_members_refresh_token_used_again_later_revokes_their_sign_ins_on_every_device() {
        // given
        var staffMember = createStaffMember("VETERINARIAN");
        var stolen = signInStaffMemberOnDevice(staffMember);
        var otherDevice = signInStaffMemberOnDevice(staffMember);
        var admin = signInFirstAdminOnDevice();
        var refreshed = staffTokensIn(requestStaffRefresh(api, stolen.refreshToken()));
        clock.advance(Duration.ofSeconds(31));

        // when
        var response = requestStaffRefresh(api, stolen.refreshToken());

        // then
        expectRefused(response, 401, "invalid-refresh-token");
        expectRefused(requestStaffRefresh(api, refreshed.refreshToken()), 401, "invalid-refresh-token");
        expectRefused(requestStaffRefresh(api, otherDevice.refreshToken()), 401, "invalid-refresh-token");
        requestStaffRefresh(api, admin.refreshToken()).expectStatus().isOk();
    }

    @Test
    void refresh_token_of_a_revoked_sign_in_leaves_a_later_sign_in_alive() {
        // given
        var phoneNumber = uniquePhoneNumber();
        var stolen = signInCustomerOnDevice(phoneNumber);
        customerTokensIn(requestCustomerRefresh(api, stolen.refreshToken()));
        clock.advance(Duration.ofSeconds(31));
        expectRefused(requestCustomerRefresh(api, stolen.refreshToken()), 401, "invalid-refresh-token");
        var signedInAgain = signInCustomerOnDevice(phoneNumber);

        // when
        var response = requestCustomerRefresh(api, stolen.refreshToken());

        // then
        expectRefused(response, 401, "invalid-refresh-token");
        requestCustomerRefresh(api, signedInAgain.refreshToken()).expectStatus().isOk();
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void refresh_tokens_never_appear_in_the_log(CapturedOutput log) {
        // given
        var signedIn = signInNewCustomerOnDevice();

        // when
        var refreshed = customerTokensIn(requestCustomerRefresh(api, signedIn.refreshToken()));
        clock.advance(Duration.ofSeconds(31));
        var reused = requestCustomerRefresh(api, signedIn.refreshToken());

        // then
        expectRefused(reused, 401, "invalid-refresh-token");
        assertThat(log).contains("Revoked").doesNotContain(signedIn.refreshToken(), refreshed.refreshToken());
    }
}
