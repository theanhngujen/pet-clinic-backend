package vn.phsms.auth.service;

import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import vn.phsms.auth.entity.App;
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
    private final SignInService signIns;
    private final AccessTokens accessTokens;

    CustomerSignIn(
            FirebaseTokenVerifier firebaseTokens,
            CustomersFacade customers,
            SignInService signIns,
            AccessTokens accessTokens) {
        this.firebaseTokens = firebaseTokens;
        this.customers = customers;
        this.signIns = signIns;
        this.accessTokens = accessTokens;
    }

    /**
     * Signs a Customer in with the Firebase ID token proving they own a phone number. The access token acts for the
     * Customer Account of the Customer with that number, which is created on the first sign-in.
     */
    public IssuedTokens signIn(String firebaseIdToken) {
        var phoneNumber = firebaseTokens
                .verifiedPhoneNumber(firebaseIdToken)
                .orElseThrow(() -> new DomainException(
                        "invalid-firebase-token", HttpStatus.UNAUTHORIZED, "The Firebase ID token is not valid"));
        var customerAccountId = customers.customerAccountIdFor(phoneNumber);
        log.info("Customer Account {} signed in", customerAccountId);
        return issue(customerAccountId, signIns.startForCustomer(customerAccountId));
    }

    /**
     * Keeps a Customer signed in. Fails with {@link SignInService#invalidRefreshToken} when there is no refresh token
     * or it does not work.
     */
    public IssuedTokens refresh(@Nullable String refreshToken) {
        var refreshed = signIns.refresh(App.MOBILE, refreshToken).orElseThrow(SignInService::invalidRefreshToken);
        return issue(refreshed.personId(), refreshed.refreshToken());
    }

    /** Signs a Customer out of the device with this refresh token, if there is one and it is known. */
    public void signOut(@Nullable String refreshToken) {
        signIns.signOut(App.MOBILE, refreshToken);
    }

    private IssuedTokens issue(UUID customerAccountId, String refreshToken) {
        return new IssuedTokens(accessTokens.issue(new Actor(customerAccountId, Role.CUSTOMER, null)), refreshToken);
    }
}
