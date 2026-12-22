package vn.phsms.auth.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.auth.dto.AccessTokenResponse;
import vn.phsms.auth.dto.CustomerSignInRequest;
import vn.phsms.auth.service.CustomerSignIn;

@RestController
@RequestMapping("/api/v1/auth/customers")
class CustomerSignInController {

    private final CustomerSignIn customerSignIn;

    CustomerSignInController(CustomerSignIn customerSignIn) {
        this.customerSignIn = customerSignIn;
    }

    /** Exchanges a Firebase ID token for an access token of the API; the API never sends OTPs itself. */
    @SecurityRequirements
    @PostMapping("/sign-in")
    AccessTokenResponse signIn(@Valid @RequestBody CustomerSignInRequest request) {
        return customerSignIn.signIn(request.idToken());
    }
}
