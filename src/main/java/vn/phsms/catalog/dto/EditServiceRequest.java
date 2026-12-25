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
 * A Service as an Admin edits it, the same as {@link CreateServiceRequest}, with the {@code version} the Admin last
 * read: an edit based on an older version is refused with concurrent-modification. {@code requiresAnesthesia} is
 * required, so that a new price never takes the mark off by leaving it out.
 */
public record EditServiceRequest(
        @NotNull UUID serviceCategoryId,
        @NotBlank @Size(max = 200) String name,
        @PositiveOrZero @Max(PriceLimit.MAX_VND) @Nullable Long price,
        @Size(max = 20) @Nullable List<@Valid @NotNull WeightTierRequest> weightTiers,
        @NotNull Boolean requiresAnesthesia,
        @NotNull Long version) {

    /** The Weight Tiers given, or none. */
    public List<WeightTier> toWeightTiers() {
        return WeightTierRequest.toWeightTiers(weightTiers);
    }
}
