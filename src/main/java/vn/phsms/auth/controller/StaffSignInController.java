package vn.phsms.auth.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.auth.dto.AccessTokenResponse;
import vn.phsms.auth.dto.StaffSignInRequest;
import vn.phsms.auth.service.StaffSignIn;

@RestController
@RequestMapping("/api/v1/auth/staff")
class StaffSignInController {

    private final StaffSignIn staffSignIn;

    StaffSignInController(StaffSignIn staffSignIn) {
        this.staffSignIn = staffSignIn;
    }

    @SecurityRequirements
    @PostMapping("/sign-in")
    AccessTokenResponse signIn(@Valid @RequestBody StaffSignInRequest request) {
        return staffSignIn.signIn(request.username(), request.password());
    }
}
