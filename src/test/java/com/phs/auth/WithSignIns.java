package com.phs.auth;

import static com.phs.auth.AuthApi.customerTokensIn;
import static com.phs.auth.AuthApi.staffTokensIn;

import com.phs.auth.AuthApi.Tokens;
import com.phs.support.ApiTest;
import java.util.List;
import java.util.function.Function;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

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

    /** Fails the test if one of these refresh tokens works; an empty text stands for none. */
    static void expectNoneWorks(List<String> refreshTokens, Function<String, ResponseSpec> refresh) {
        refreshTokens.stream()
                .filter(refreshToken -> !refreshToken.isEmpty())
                .forEach(refreshToken -> expectRefused(refresh.apply(refreshToken), 401, "invalid-refresh-token"));
    }

    Tokens signInFirstAdminOnDevice() {
        return staffTokensIn(requestSignIn(api, FIRST_ADMIN_USERNAME, FIRST_ADMIN_PASSWORD));
    }
}
