package vn.phsms.auth;

import static org.awaitility.Awaitility.await;
import static vn.phsms.auth.AuthApi.requestCustomerRefresh;
import static vn.phsms.customers.CustomersApi.changePhoneNumber;
import static vn.phsms.customers.CustomersApi.currentCustomerId;

import org.junit.jupiter.api.Test;

/** Sign-Ins are revoked shortly after the response to Customer Service Staff, so the test waits for it. */
class RevokeSignInsOfClosedCustomerAccountTest extends WithSignIns {

    @Test
    void phone_number_change_revokes_the_sign_ins_of_the_customer_and_of_the_one_who_gave_it_up() {
        // given
        var newPhoneNumber = uniquePhoneNumber();
        var customer = signInNewCustomerOnDevice();
        var customerId = currentCustomerId(signedIn(customer.accessToken()));
        var signedUpWithNewNumber = signInCustomerOnDevice(newPhoneNumber);
        var somebodyElse = signInNewCustomerOnDevice();

        // when
        changePhoneNumber(asNewStaffMember("CUSTOMER_SERVICE_STAFF"), customerId, newPhoneNumber);

        // then
        await().untilAsserted(() ->
                expectRefused(requestCustomerRefresh(api, customer.refreshToken()), 401, "invalid-refresh-token"));
        await().untilAsserted(() -> expectRefused(
                requestCustomerRefresh(api, signedUpWithNewNumber.refreshToken()), 401, "invalid-refresh-token"));
        requestCustomerRefresh(api, somebodyElse.refreshToken()).expectStatus().isOk();
    }
}
