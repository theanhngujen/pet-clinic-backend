package vn.phsms.auth.controller;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.auth.dto.CustomerRefreshRequest;
import vn.phsms.auth.dto.CustomerSignInRequest;
import vn.phsms.auth.dto.CustomerTokenResponse;
import vn.phsms.auth.service.CustomerSignIn;
import vn.phsms.auth.service.IssuedTokens;

@RestController
@RequestMapping("/api/v1/auth/customers")
class CustomerSignInController {

    private final CustomerSignIn customerSignIn;

    CustomerSignInController(CustomerSignIn customerSignIn) {
        this.customerSignIn = customerSignIn;
    }

    /** Exchanges a Firebase ID token for the tokens of the API; the API never sends OTPs itself. */
    @PostMapping("/sign-in")
    CustomerTokenResponse signIn(@Valid @RequestBody CustomerSignInRequest request) {
        return toResponse(customerSignIn.signIn(request.idToken()));
    }

    /** Keeps the Customer signed in: answers the next access token and the refresh token to use after this one. */
    @PostMapping("/refresh")
    CustomerTokenResponse refresh(@RequestBody CustomerRefreshRequest request) {
        return toResponse(customerSignIn.refresh(request.refreshToken()));
    }

    private static CustomerTokenResponse toResponse(IssuedTokens tokens) {
        return CustomerTokenResponse.of(tokens.accessToken(), tokens.refreshToken());
    }
}
