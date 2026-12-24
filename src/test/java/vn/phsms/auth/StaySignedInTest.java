package vn.phsms.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.auth.AuthApi.REFRESH_TOKEN_COOKIE;
import static vn.phsms.auth.AuthApi.STAFF_AUTH;
import static vn.phsms.auth.AuthApi.customerTokensIn;
import static vn.phsms.auth.AuthApi.requestCustomerRefresh;
import static vn.phsms.auth.AuthApi.requestStaffRefresh;
import static vn.phsms.auth.AuthApi.staffTokensIn;
import static vn.phsms.customers.CustomersApi.CURRENT_CUSTOMER;
import static vn.phsms.staff.StaffApi.CURRENT_STAFF_MEMBER;
import static vn.phsms.staff.StaffApi.requestMoveStaffMember;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.auth.AuthApi.Tokens;

class StaySignedInTest extends WithSignIns {

    @Test
    void staff_sign_in_hands_the_refresh_token_out_only_in_a_cookie_that_scripts_cannot_read() {
        // when
        var response = requestSignIn(api, FIRST_ADMIN_USERNAME, FIRST_ADMIN_PASSWORD);

        // then
        expectRefreshTokenOnlyInCookie(response);
    }

    @Test
    void customer_sign_in_hands_the_refresh_token_out_in_the_body_and_sets_no_cookie() {
        // when
        var response = requestCustomerSignIn(firebaseTokenVerifier.issueToken(uniquePhoneNumber()));

        // then
        expectRefreshTokenOnlyInBody(response);
    }

    @Test
    void staff_member_refreshes_into_an_access_token_that_works_after_the_first_one_expired() {
        // given
        var staffMember = createStaffMember("VETERINARIAN");
        var signedIn = signInStaffMemberOnDevice(staffMember);
        clock.advance(Duration.ofMinutes(16));

        // when
        var response = requestStaffRefresh(api, signedIn.refreshToken());

        // then
        var refreshed = expectRefreshTokenOnlyInCookie(response);
        assertThat(refreshed.refreshToken()).isNotEqualTo(signedIn.refreshToken());
        signedIn(refreshed.accessToken())
                .get()
                .uri(CURRENT_STAFF_MEMBER)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.id")
                .isEqualTo(staffMember.id().toString());
    }

    @Test
    void customer_refreshes_into_an_access_token_that_works_after_the_first_one_expired() {
        // given
        var phoneNumber = uniquePhoneNumber();
        var signedIn = signInCustomerOnDevice(phoneNumber);
        clock.advance(Duration.ofMinutes(16));

        // when
        var response = requestCustomerRefresh(api, signedIn.refreshToken());

        // then
        var refreshed = expectRefreshTokenOnlyInBody(response);
        assertThat(refreshed.refreshToken()).isNotEqualTo(signedIn.refreshToken());
        signedIn(refreshed.accessToken())
                .get()
                .uri(CURRENT_CUSTOMER)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.phoneNumber")
                .isEqualTo(phoneNumber);
    }

    @Test
    void sign_in_refreshed_every_29_days_stays_alive() {
        // given
        var tokens = signInNewCustomerOnDevice();

        // when
        for (var refresh = 1; refresh <= 3; refresh++) {
            clock.advance(Duration.ofDays(29));
            tokens = customerTokensIn(requestCustomerRefresh(api, tokens.refreshToken()));
        }

        // then
        signedIn(tokens.accessToken())
                .get()
                .uri(CURRENT_CUSTOMER)
                .exchange()
                .expectStatus()
                .isOk();
    }

    @Test
    void refresh_succeeds_when_the_request_also_carries_an_expired_access_token() {
        // given
        var staffMember = signInFirstAdminOnDevice();
        var customer = signInNewCustomerOnDevice();
        clock.advance(Duration.ofMinutes(16));

        // when
        var staffResponse = requestStaffRefresh(signedIn(staffMember.accessToken()), staffMember.refreshToken());
        var customerResponse = requestCustomerRefresh(signedIn(customer.accessToken()), customer.refreshToken());

        // then
        staffResponse.expectStatus().isOk();
        customerResponse.expectStatus().isOk();
    }

    @Test
    void staff_member_moved_to_another_clinic_stays_signed_in_and_acts_for_the_new_clinic() {
        // given
        var staffMember = createStaffMember("CUSTOMER_SERVICE_STAFF");
        var signedIn = signInStaffMemberOnDevice(staffMember);
        var newClinicId = createUniqueClinic();
        requestMoveStaffMember(asFirstAdmin(), staffMember.id(), newClinicId, staffMember.version())
                .expectStatus()
                .isOk();

        // when
        var refreshed = staffTokensIn(requestStaffRefresh(api, signedIn.refreshToken()));

        // then
        signedIn(refreshed.accessToken())
                .get()
                .uri(CURRENT_STAFF_MEMBER)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.clinicId")
                .isEqualTo(newClinicId.toString());
    }

    private static Tokens expectRefreshTokenOnlyInCookie(ResponseSpec response) {
        response.expectCookie()
                .httpOnly(REFRESH_TOKEN_COOKIE, true)
                .expectCookie()
                .secure(REFRESH_TOKEN_COOKIE, true)
                .expectCookie()
                .sameSite(REFRESH_TOKEN_COOKIE, "Strict")
                .expectCookie()
                .path(REFRESH_TOKEN_COOKIE, STAFF_AUTH)
                .expectCookie()
                .maxAge(REFRESH_TOKEN_COOKIE, Duration.ofDays(30));
        var body =
                response.expectBody().jsonPath("$.refreshToken").doesNotExist().returnResult();
        var tokens = staffTokensIn(response);
        assertThat(tokens.refreshToken()).isNotBlank();
        assertThat(new String(body.getResponseBodyContent(), StandardCharsets.UTF_8))
                .doesNotContain(tokens.refreshToken());
        return tokens;
    }

    private static Tokens expectRefreshTokenOnlyInBody(ResponseSpec response) {
        response.expectHeader().doesNotExist(HttpHeaders.SET_COOKIE);
        var tokens = customerTokensIn(response);
        assertThat(tokens.refreshToken()).isNotBlank();
        return tokens;
    }
}
