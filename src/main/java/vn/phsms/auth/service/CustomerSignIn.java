package vn.phsms.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import vn.phsms.auth.dto.AccessTokenResponse;
import vn.phsms.auth.firebase.FirebaseTokenVerifier;
import vn.phsms.customers.CustomersFacade;
import vn.phsms.shared.Actor;
import vn.phsms.shared.DomainException;
import vn.phsms.shared.Role;

@Service
public class CustomerSignIn {

    private static final Logger log = LoggerFactory.getLogger(CustomerSignIn.class);

    private final FirebaseTokenVerifier firebaseTokens;
    private final CustomersFacade customers;
    private final AccessTokens accessTokens;

    CustomerSignIn(FirebaseTokenVerifier firebaseTokens, CustomersFacade customers, AccessTokens accessTokens) {
        this.firebaseTokens = firebaseTokens;
        this.customers = customers;
        this.accessTokens = accessTokens;
    }

    /**
     * Signs a Customer in with the Firebase ID token proving they own a phone number. The access token acts for the
     * Customer Account of the Customer with that number, which is created on the first sign-in.
     */
    public AccessTokenResponse signIn(String firebaseIdToken) {
        var phoneNumber = firebaseTokens
                .verifiedPhoneNumber(firebaseIdToken)
                .orElseThrow(() -> new DomainException(
                        "invalid-firebase-token", HttpStatus.UNAUTHORIZED, "The Firebase ID token is not valid"));
        var customerAccountId = customers.customerAccountIdFor(phoneNumber);
        log.info("Customer Account {} signed in", customerAccountId);
        return accessTokens.issue(new Actor(customerAccountId, Role.CUSTOMER, null));
    }
}
