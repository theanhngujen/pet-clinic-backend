package com.phs.visits.dto;

import com.phs.shared.PriceLimit;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * The price in whole VND a Veterinarian charges for a Service performed instead of its list price, why, and the
 * {@code version} of the Service performed the client last read.
 */
public record OverridePriceRequest(
        @NotNull @PositiveOrZero @Max(PriceLimit.MAX_VND) Long price,
        @NotBlank @Size(max = 500) String reason,
        @NotNull Long version) {}
