package vn.phsms.billing.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.phsms.billing.entity.PaymentMethod;

/** Why the money of a paid Invoice was returned to the Customer, and how. */
public record RefundRequest(
        @NotBlank @Size(max = 500) String reason, @NotNull PaymentMethod method) {}
