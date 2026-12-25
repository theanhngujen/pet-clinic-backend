package vn.phsms.visits.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Why a Veterinarian decides that a Visit goes on without an Anesthesia Consent. */
public record GoOnWithoutAnesthesiaConsentRequest(
        @NotBlank @Size(max = 500) String reason) {}
