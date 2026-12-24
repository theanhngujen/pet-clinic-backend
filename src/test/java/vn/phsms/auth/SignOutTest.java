package vn.phsms.auth;

import static vn.phsms.auth.AuthApi.CUSTOMER_SIGN_OUT;
import static vn.phsms.auth.AuthApi.REFRESH_TOKEN_COOKIE;
import static vn.phsms.auth.AuthApi.STAFF_AUTH;
import static vn.phsms.auth.AuthApi.STAFF_SIGN_OUT;
import static vn.phsms.auth.AuthApi.customerTokensIn;
import static vn.phsms.auth.AuthApi.refreshTokenOrNone;
import static vn.phsms.auth.AuthApi.requestCustomerRefresh;
import static vn.phsms.auth.AuthApi.requestCustomerSignOut;
import static vn.phsms.auth.AuthApi.requestStaffRefresh;
import static vn.phsms.auth.AuthApi.requestStaffSignOut;
import static vn.phsms.auth.AuthApi.staffTokensIn;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

class SignOutTest extends WithSignIns {

    @Test
    void customer_who_signed_out_cannot_refresh_also_not_with_a_token_spent_less_than_30_seconds_ago() {
        // given
        var spent = signInNewCustomerOnDevice();
        var newest = customerTokensIn(requestCustomerRefresh(api, spent.refreshToken()));
        clock.advance(Duration.ofSeconds(10));

        // when
        var response = requestCustomerSignOut(api, newest.refreshToken());

        // then
        response.expectStatus().isNoContent();
        expectRefused(requestCustomerRefresh(api, newest.refreshToken()), 401, "invalid-refresh-token");
        expectRefused(requestCustomerRefresh(api, spent.refreshToken()), 401, "invalid-refresh-token");
    }

    @Test
    void staff_member_who_signed_out_cannot_refresh_also_not_with_a_token_spent_less_than_30_seconds_ago() {
        // given
        var spent = signInFirstAdminOnDevice();
        var newest = staffTokensIn(requestStaffRefresh(api, spent.refreshToken()));
        clock.advance(Duration.ofSeconds(10));

        // when
        var response = requestStaffSignOut(api, newest.refreshToken());

        // then
        response.expectStatus().isNoContent();
        expectRefused(requestStaffRefresh(api, newest.refreshToken()), 401, "invalid-refresh-token");
        expectRefused(requestStaffRefresh(api, spent.refreshToken()), 401, "invalid-refresh-token");
    }

    @Test
    void signing_out_leaves_the_sign_ins_on_other_devices_alive() {
        // given
        var phoneNumber = uniquePhoneNumber();
        var customer = signInCustomerOnDevice(phoneNumber);
        var otherDeviceOfCustomer = signInCustomerOnDevice(phoneNumber);
        var admin = signInFirstAdminOnDevice();
        var otherDeviceOfAdmin = signInFirstAdminOnDevice();

        // when
        requestCustomerSignOut(api, customer.refreshToken()).expectStatus().isNoContent();
        requestStaffSignOut(api, admin.refreshToken()).expectStatus().isNoContent();

        // then
        requestCustomerRefresh(api, otherDeviceOfCustomer.refreshToken())
                .expectStatus()
                .isOk();
        requestStaffRefresh(api, otherDeviceOfAdmin.refreshToken())
                .expectStatus()
                .isOk();
    }

    @Test
    void staff_sign_out_removes_the_cookie() {
        // given
        var admin = signInFirstAdminOnDevice();

        // when
        var response = requestStaffSignOut(api, admin.refreshToken());

        // then
        response.expectStatus().isNoContent();
        expectCookieRemoved(response);
    }

    @Test
    void signing_out_works_after_the_access_token_expired() {
        // given
        var admin = signInFirstAdminOnDevice();
        var customer = signInNewCustomerOnDevice();
        clock.advance(Duration.ofMinutes(16));

        // when
        var staffResponse = requestStaffSignOut(signedIn(admin.accessToken()), admin.refreshToken());
        var customerResponse = requestCustomerSignOut(signedIn(customer.accessToken()), customer.refreshToken());

        // then
        staffResponse.expectStatus().isNoContent();
        customerResponse.expectStatus().isNoContent();
        expectRefused(requestStaffRefresh(api, admin.refreshToken()), 401, "invalid-refresh-token");
        expectRefused(requestCustomerRefresh(api, customer.refreshToken()), 401, "invalid-refresh-token");
    }

    @Test
    void signing_out_with_an_unknown_refresh_token_answers_no_content() {
        // given
        var unknown = "%zz";

        // when
        var customerResponse = requestCustomerSignOut(api, unknown);
        var staffResponse = requestStaffSignOut(api, unknown);

        // then
        customerResponse.expectStatus().isNoContent();
        staffResponse.expectStatus().isNoContent();
        expectCookieRemoved(staffResponse);
    }

    @Test
    void signing_out_with_an_expired_refresh_token_answers_no_content() {
        // given
        var customer = signInNewCustomerOnDevice();
        var admin = signInFirstAdminOnDevice();
        clock.advance(Duration.ofDays(30));

        // when
        var customerResponse = requestCustomerSignOut(api, customer.refreshToken());
        var staffResponse = requestStaffSignOut(api, admin.refreshToken());

        // then
        customerResponse.expectStatus().isNoContent();
        staffResponse.expectStatus().isNoContent();
    }

    @Test
    void signing_out_with_an_expired_refresh_token_ends_its_sign_in_that_was_refreshed_since() {
        // given
        var expired = signInNewCustomerOnDevice();
        clock.advance(Duration.ofDays(1));
        var newest = customerTokensIn(requestCustomerRefresh(api, expired.refreshToken()));
        clock.advance(Duration.ofDays(29));

        // when
        var response = requestCustomerSignOut(api, expired.refreshToken());

        // then
        response.expectStatus().isNoContent();
        expectRefused(requestCustomerRefresh(api, newest.refreshToken()), 401, "invalid-refresh-token");
    }

    @Test
    void signing_out_again_answers_no_content() {
        // given
        var customer = signInNewCustomerOnDevice();
        var admin = signInFirstAdminOnDevice();
        requestCustomerSignOut(api, customer.refreshToken()).expectStatus().isNoContent();
        requestStaffSignOut(api, admin.refreshToken()).expectStatus().isNoContent();

        // when
        var customerResponse = requestCustomerSignOut(api, customer.refreshToken());
        var staffResponse = requestStaffSignOut(api, admin.refreshToken());

        // then
        customerResponse.expectStatus().isNoContent();
        staffResponse.expectStatus().isNoContent();
    }

    @Test
    void signing_out_without_a_refresh_token_answers_no_content() {
        // when
        var staffResponse = api.post().uri(STAFF_SIGN_OUT).exchange();
        var customerResponse = api.post().uri(CUSTOMER_SIGN_OUT).exchange();
        var emptyCustomerResponse = api.post()
                .uri(CUSTOMER_SIGN_OUT)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of())
                .exchange();

        // then
        staffResponse.expectStatus().isNoContent();
        customerResponse.expectStatus().isNoContent();
        emptyCustomerResponse.expectStatus().isNoContent();
    }

    @Test
    void refresh_token_of_the_other_app_signs_nobody_out() {
        // given
        var customer = signInNewCustomerOnDevice();
        var admin = signInFirstAdminOnDevice();

        // when
        var customerAtStaff = requestStaffSignOut(api, customer.refreshToken());
        var staffAtCustomers = requestCustomerSignOut(api, admin.refreshToken());

        // then
        customerAtStaff.expectStatus().isNoContent();
        staffAtCustomers.expectStatus().isNoContent();
        requestCustomerRefresh(api, customer.refreshToken()).expectStatus().isOk();
        requestStaffRefresh(api, admin.refreshToken()).expectStatus().isOk();
    }

    /** With one refresh alone, it would rarely fall between the sign-out reading the Sign-In and revoking it. */
    @RepeatedTest(5)
    void refreshes_sent_at_the_same_time_as_a_sign_out_leave_no_sign_in_alive() throws Exception {
        // given
        var customer = signInNewCustomerOnDevice();
        var requests = new ArrayList<Callable<String>>();
        requests.add(() -> {
            requestCustomerSignOut(api, customer.refreshToken()).expectStatus().isNoContent();
            return "";
        });
        for (var refresh = 0; refresh < 8; refresh++) {
            requests.add(() -> refreshTokenOrNone(requestCustomerRefresh(api, customer.refreshToken())));
        }

        // when
        var answers = atOnce(requests);

        // then
        expectRefused(requestCustomerRefresh(api, customer.refreshToken()), 401, "invalid-refresh-token");
        for (var refreshToken : answers) {
            if (!refreshToken.isEmpty()) {
                expectRefused(requestCustomerRefresh(api, refreshToken), 401, "invalid-refresh-token");
            }
        }
    }

    private static void expectCookieRemoved(ResponseSpec response) {
        response.expectCookie()
                .valueEquals(REFRESH_TOKEN_COOKIE, "")
                .expectCookie()
                .maxAge(REFRESH_TOKEN_COOKIE, Duration.ZERO)
                // A browser removes a cookie only when it is given the path it was set with.
                .expectCookie()
                .path(REFRESH_TOKEN_COOKIE, STAFF_AUTH);
    }
}
