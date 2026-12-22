package vn.phsms.catalog.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import vn.phsms.shared.PriceLimit;

/** A new Medicine as an Admin creates it: its name and its price per unit in whole VND. */
public record CreateMedicineRequest(
        @NotBlank @Size(max = 200) String name,
        @NotNull @PositiveOrZero @Max(PriceLimit.MAX_VND) Long price) {}
