package vn.phsms.customers.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * A Customer's new name and contact details, with the {@code version} they last read: an edit based on an older version
 * is refused with concurrent-modification. A contact detail left out is cleared. The phone number is not among them: it
 * is the Customer's identity, which only Customer Service Staff change (ADR 0001).
 */
public record EditCustomerDetailsRequest(
        @NotBlank @Size(max = 200) String name,
        @Email @Size(max = 254) @Nullable String email,
        @Size(max = 500) @Nullable String address,
        @NotNull Long version) {}
