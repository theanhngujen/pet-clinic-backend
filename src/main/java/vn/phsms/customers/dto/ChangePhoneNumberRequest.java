package vn.phsms.customers.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * A Customer's new phone number, in any common format, with the {@code version} of the Customer last read: a change
 * based on an older version is refused with concurrent-modification.
 */
public record ChangePhoneNumberRequest(
        @NotBlank @Size(max = 32) String phoneNumber,
        @NotNull Long version) {}
