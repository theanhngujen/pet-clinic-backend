package vn.phsms.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StaffSignInRequest(
        @NotBlank @Size(max = 64) String username, @NotBlank String password) {}
