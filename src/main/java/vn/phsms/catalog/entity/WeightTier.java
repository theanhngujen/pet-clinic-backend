package vn.phsms.catalog.entity;

import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import vn.phsms.shared.DomainException;

/**
 * A range of Pet weight that sets the price of a grooming Service: from {@code minWeightKg} up to, but not including,
 * {@code maxWeightKg}, or every weight from {@code minWeightKg} up when that is null. The price is whole VND.
 */
@Embeddable
public record WeightTier(BigDecimal minWeightKg, @Nullable BigDecimal maxWeightKg, long price) {

    /** Fails with weight-tier-empty when the upper bound is not above the lower bound, so no weight falls in it. */
    void requireNotEmpty() {
        if (maxWeightKg != null && maxWeightKg.compareTo(minWeightKg) <= 0) {
            throw new DomainException(
                    "weight-tier-empty",
                    HttpStatus.BAD_REQUEST,
                    "The Weight Tier from " + minWeightKg + " kg must end above " + minWeightKg + " kg");
        }
    }
}
