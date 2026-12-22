package vn.phsms.billing.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** The cash a Customer paid, in whole VND, which has to be the total of the Invoice. */
public record PayInCashRequest(
        @NotNull @PositiveOrZero @Max(MAX_VND) Long amount) {

    /** The largest number the JavaScript of the web app holds exactly; no total comes near it. */
    private static final long MAX_VND = 9_007_199_254_740_991L;
}
