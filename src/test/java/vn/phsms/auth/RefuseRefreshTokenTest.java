package vn.phsms.auth;

import static vn.phsms.auth.AuthApi.requestCustomerRefresh;
import static vn.phsms.auth.AuthApi.requestStaffRefresh;
import static vn.phsms.staff.StaffApi.requestDeactivateStaffMember;

import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class RefuseRefreshTokenTest extends WithSignIns {

    @Test
    void sign_in_left_unused_for_30_days_is_refused() {
        // given
        var customer = signInNewCustomerOnDevice();
        var staffMember = signInFirstAdminOnDevice();
        clock.advance(Duration.ofDays(30));

        // when
        var customerResponse = requestCustomerRefresh(api, customer.refreshToken());
        var staffResponse = requestStaffRefresh(api, staffMember.refreshToken());

        // then
        expectRefused(customerResponse, 401, "invalid-refresh-token");
        expectRefused(staffResponse, 401, "invalid-refresh-token");
    }

    @Test
    void unknown_refresh_token_is_refused() {
        // given
        var unknown = "not-a-refresh-token";

        // when
        var customerResponse = requestCustomerRefresh(api, unknown);
        var staffResponse = requestStaffRefresh(api, unknown);

        // then
        expectRefused(customerResponse, 401, "invalid-refresh-token");
        expectRefused(staffResponse, 401, "invalid-refresh-token");
    }

    @Test
    void malformed_refresh_token_cookie_is_refused() {
        // given
        var notUrlEncoded = "%zz";

        // when
        var response = requestStaffRefresh(api, notUrlEncoded);

        // then
        expectRefused(response, 401, "invalid-refresh-token");
    }

    @Test
    void request_without_a_refresh_token_is_refused() {
        // when
        var customerResponse = api.post()
                .uri(AuthApi.CUSTOMER_REFRESH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of())
                .exchange();
        var staffResponse = api.post().uri(AuthApi.STAFF_REFRESH).exchange();

        // then
        expectRefused(customerResponse, 401, "invalid-refresh-token");
        expectRefused(staffResponse, 401, "invalid-refresh-token");
    }

    @Test
    void refresh_token_of_the_other_app_is_refused_and_still_works_in_its_own() {
        // given
        var customer = signInNewCustomerOnDevice();
        var staffMember = signInFirstAdminOnDevice();

        // when
        var customerAtStaff = requestStaffRefresh(api, customer.refreshToken());
        var staffAtCustomers = requestCustomerRefresh(api, staffMember.refreshToken());

        // then
        expectRefused(customerAtStaff, 401, "invalid-refresh-token");
        expectRefused(staffAtCustomers, 401, "invalid-refresh-token");
        // Past the 30 seconds a spent token works for, so the refused requests did not spend it.
        clock.advance(Duration.ofSeconds(31));
        requestCustomerRefresh(api, customer.refreshToken()).expectStatus().isOk();
        requestStaffRefresh(api, staffMember.refreshToken()).expectStatus().isOk();
    }

    @Test
    void deactivated_staff_member_cannot_refresh() {
        // given
        var staffMember = createStaffMember("CUSTOMER_SERVICE_STAFF");
        var signedIn = signInStaffMemberOnDevice(staffMember);
        requestDeactivateStaffMember(asFirstAdmin(), staffMember.id())
                .expectStatus()
                .isOk();

        // when
        var response = requestStaffRefresh(api, signedIn.refreshToken());

        // then
        expectRefused(response, 401, "invalid-refresh-token");
    }
}
