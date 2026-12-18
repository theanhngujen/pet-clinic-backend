package vn.phsms.clinics.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * The new details of a Clinic, with the {@code version} the Admin last read: an edit based on an older version is
 * refused with concurrent-modification.
 */
public record EditClinicRequest(
        @NotBlank @Size(max = 200) String name,
        @NotBlank @Size(max = 500) String address,

        @NotBlank @Pattern(regexp = CreateClinicRequest.PHONE, message = "must be a phone number")
        String phone,

        @NotNull Long version) {}
