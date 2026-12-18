package vn.phsms.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The Firebase ID token the mobile app received after the Customer verified their phone number by OTP. */
public record CustomerSignInRequest(
        @NotBlank @Size(max = 4096) String idToken) {}
