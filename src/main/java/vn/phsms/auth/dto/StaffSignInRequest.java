package vn.phsms.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record StaffSignInRequest(
        @NotBlank String username, @NotBlank String password) {}
