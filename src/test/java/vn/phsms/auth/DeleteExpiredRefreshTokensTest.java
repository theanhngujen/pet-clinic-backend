package vn.phsms.auth;

import static vn.phsms.auth.AuthApi.customerTokensIn;
import static vn.phsms.auth.AuthApi.requestCustomerRefresh;
import static vn.phsms.auth.AuthApi.requestCustomerSignOut;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class DeleteExpiredRefreshTokensTest extends WithSignIns {

    /** Signing out with a known token ends its Sign-In, so a Sign-In that stays alive shows that the token is gone. */
    @Test
    void refresh_token_is_deleted_once_its_30_days_are_over_and_its_sign_in_stays_alive() {
        // given
        var expired = signInNewCustomerOnDevice();
        clock.advance(Duration.ofDays(1));
        var newest = customerTokensIn(requestCustomerRefresh(api, expired.refreshToken()));
        clock.advance(Duration.ofDays(29).plusSeconds(31));

        // when
        deleteExpiredRefreshTokens();

        // then
        requestCustomerSignOut(api, expired.refreshToken()).expectStatus().isNoContent();
        requestCustomerRefresh(api, newest.refreshToken()).expectStatus().isOk();
    }

    @Test
    void spent_refresh_token_stays_for_its_30_days_so_using_it_again_still_revokes_the_sign_in() {
        // given
        var spent = signInNewCustomerOnDevice();
        var newest = customerTokensIn(requestCustomerRefresh(api, spent.refreshToken()));
        clock.advance(Duration.ofDays(30).minusSeconds(1));

        // when
        deleteExpiredRefreshTokens();

        // then
        expectRefused(requestCustomerRefresh(api, spent.refreshToken()), 401, "invalid-refresh-token");
        expectRefused(requestCustomerRefresh(api, newest.refreshToken()), 401, "invalid-refresh-token");
    }

    @Test
    void refresh_token_first_used_right_before_it_expired_still_works_again_within_30_seconds() {
        // given
        var signedIn = signInNewCustomerOnDevice();
        clock.advance(Duration.ofDays(30).minusSeconds(1));
        customerTokensIn(requestCustomerRefresh(api, signedIn.refreshToken()));
        clock.advance(Duration.ofSeconds(30));

        // when
        deleteExpiredRefreshTokens();

        // then
        requestCustomerRefresh(api, signedIn.refreshToken()).expectStatus().isOk();
    }

    private void deleteExpiredRefreshTokens() {
        runJob("RefreshTokenCleanupJob.deleteExpired");
    }
}
