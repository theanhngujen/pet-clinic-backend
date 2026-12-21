package vn.phsms.catalog.dto;

import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;
import vn.phsms.catalog.entity.WeightTier;

/**
 * A Weight Tier as the API shows it: from {@code minWeightKg} up to, but not including, {@code maxWeightKg}, which is
 * null for the heaviest tier, and its price in whole VND.
 */
public record WeightTierResponse(
        BigDecimal minWeightKg, @Nullable BigDecimal maxWeightKg, long price) {

    public static WeightTierResponse of(WeightTier tier) {
        return new WeightTierResponse(tier.minWeightKg(), tier.maxWeightKg(), tier.price());
    }
}
