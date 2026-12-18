package vn.phsms.clinics.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The details an Admin gives when creating a Clinic. */
public record CreateClinicRequest(
        @NotBlank @Size(max = 200) String name,
        @NotBlank @Size(max = 500) String address,

        @NotBlank @Pattern(regexp = PHONE, message = "must be a phone number")
        String phone) {

    /** A phone number: digits, optionally led by +, which may be grouped with spaces, dots or hyphens. */
    static final String PHONE = "\\+?[0-9][0-9 .-]{6,18}";
}
