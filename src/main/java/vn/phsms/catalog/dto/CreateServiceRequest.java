package vn.phsms.catalog.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.catalog.entity.WeightTier;
import vn.phsms.shared.PriceLimit;

/**
 * A new Service as an Admin creates it: its Service Category, its name, and either a fixed {@code price} in whole VND
 * or, for a grooming Service, the {@code weightTiers} that price it by the Pet's weight. It requires no anesthesia when
 * {@code requiresAnesthesia} is left out.
 */
public record CreateServiceRequest(
        @NotNull UUID serviceCategoryId,
        @NotBlank @Size(max = 200) String name,
        @PositiveOrZero @Max(PriceLimit.MAX_VND) @Nullable Long price,
        @Size(max = 20) @Nullable List<@Valid @NotNull WeightTierRequest> weightTiers,
        @Nullable Boolean requiresAnesthesia) {

    /** The Weight Tiers given, or none. */
    public List<WeightTier> toWeightTiers() {
        return WeightTierRequest.toWeightTiers(weightTiers);
    }
}
