package vn.phsms.catalog.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.phsms.catalog.entity.WeightTier;
import vn.phsms.shared.PriceLimit;

/**
 * A Weight Tier of a grooming Service: from {@code minWeightKg} up to, but not including, {@code maxWeightKg}, to 10
 * grams, and its price in whole VND. The heaviest tier leaves out {@code maxWeightKg}, so it has no upper bound.
 */
public record WeightTierRequest(
        @NotNull @PositiveOrZero @Digits(integer = 3, fraction = 2)
        BigDecimal minWeightKg,

        @Positive @Digits(integer = 3, fraction = 2) @Nullable
        BigDecimal maxWeightKg,

        @NotNull @PositiveOrZero @Max(PriceLimit.MAX_VND) Long price) {

    /** The Weight Tiers of a request, or none when it leaves them out. */
    static List<WeightTier> toWeightTiers(@Nullable List<WeightTierRequest> weightTiers) {
        return weightTiers == null
                ? List.of()
                : weightTiers.stream()
                        .map(tier -> new WeightTier(tier.minWeightKg, tier.maxWeightKg, tier.price))
                        .toList();
    }
}
