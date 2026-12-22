package vn.phsms.billing.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** The cash a Customer paid, in whole VND, which has to be the total of the Invoice. */
public record PayInCashRequest(
        @NotNull @PositiveOrZero @Max(AmountLimit.MAX_VND) Long amount) {}
