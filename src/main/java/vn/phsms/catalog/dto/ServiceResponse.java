package vn.phsms.catalog.dto;

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.catalog.entity.Service;

/**
 * A Service as the API shows it: either a fixed {@code price} in whole VND, or {@code weightTiers} from the lightest
 * with a null {@code price}. One that {@code requiresAnesthesia} is added only to a Visit with an Anesthesia Consent,
 * or one that goes on without it. {@code active} is false once it is deactivated. An edit sends back the
 * {@code version} it is based on.
 */
public record ServiceResponse(
        UUID id,
        UUID serviceCategoryId,
        String name,
        @Nullable Long price,
        List<WeightTierResponse> weightTiers,
        boolean requiresAnesthesia,
        boolean active,
        long version) {

    public static ServiceResponse of(Service service) {
        return new ServiceResponse(
                service.id(),
                service.serviceCategoryId(),
                service.name(),
                service.price().orElse(null),
                service.weightTiers().stream().map(WeightTierResponse::of).toList(),
                service.requiresAnesthesia(),
                service.active(),
                service.savedVersion());
    }
}
