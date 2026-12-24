package vn.phsms.auth.service;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import vn.phsms.customers.CustomerAccountClosed;

/**
 * Revokes the Sign-Ins of a Customer Account after it was closed. Its access tokens reach no Customer from that moment,
 * so one that is started or refreshed meanwhile is harmless.
 */
@Component
class CustomerSignInRevoker {

    private final SignInService signIns;

    CustomerSignInRevoker(SignInService signIns) {
        this.signIns = signIns;
    }

    @ApplicationModuleListener
    void on(CustomerAccountClosed event) {
        signIns.revokeAllOfCustomerAccount(event.customerAccountId());
    }
}
