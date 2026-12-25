package vn.phsms.visits.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Why a Veterinarian revokes a Health Certificate, for staff and Admins only. */
public record RevokeHealthCertificateRequest(
        @NotBlank @Size(max = 500) String reason) {}
