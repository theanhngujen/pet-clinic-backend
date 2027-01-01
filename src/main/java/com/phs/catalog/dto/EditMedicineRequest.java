package com.phs.catalog.dto;

import com.phs.shared.PriceLimit;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * The new name and price per unit of a Medicine, with the {@code version} the Admin last read: an edit based on an
 * older version is refused with concurrent-modification.
 */
public record EditMedicineRequest(
        @NotBlank @Size(max = 200) String name,
        @NotNull @PositiveOrZero @Max(PriceLimit.MAX_VND) Long price,
        @NotNull Long version) {}
