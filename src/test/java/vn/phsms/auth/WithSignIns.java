package vn.phsms.auth;

import static vn.phsms.auth.AuthApi.customerTokensIn;
import static vn.phsms.auth.AuthApi.staffTokensIn;

import vn.phsms.auth.AuthApi.Tokens;
import vn.phsms.support.ApiTest;

/** Base for the tests of Sign-Ins. Each call signs in on another device. */
abstract class WithSignIns extends ApiTest {

    Tokens signInNewCustomerOnDevice() {
        return signInCustomerOnDevice(uniquePhoneNumber());
    }

    Tokens signInCustomerOnDevice(String phoneNumber) {
        return customerTokensIn(requestCustomerSignIn(firebaseTokenVerifier.issueToken(phoneNumber)));
    }

    Tokens signInStaffMemberOnDevice(NewStaffMember staffMember) {
        return staffTokensIn(requestSignIn(api, staffMember.username(), staffMember.password()));
    }

    Tokens signInFirstAdminOnDevice() {
        return staffTokensIn(requestSignIn(api, FIRST_ADMIN_USERNAME, FIRST_ADMIN_PASSWORD));
    }
}
