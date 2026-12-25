package vn.phsms.visits.dto;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.visits.entity.ServicePerformed;

/**
 * A Service performed at a Visit, with the name it had then. {@code listPrice} is what the catalog asked when it was
 * added and {@code price} what the Visit charges, both in whole VND; they differ only when a Veterinarian overrode the
 * price, and then {@code priceOverrideReason} says why. Overriding the price sends back the {@code version} it is based
 * on. Only one {@code addedByHand} can be removed by itself; any other came with another record, such as a Vaccination.
 */
public record ServicePerformedResponse(
        UUID id,
        UUID visitId,
        UUID serviceId,
        String serviceName,
        long listPrice,
        long price,
        @Nullable String priceOverrideReason,
        boolean addedByHand,
        Instant addedAt,
        long version) {

    public static ServicePerformedResponse of(ServicePerformed performed) {
        return new ServicePerformedResponse(
                performed.id(),
                performed.visitId(),
                performed.serviceId(),
                performed.serviceName(),
                performed.listPrice(),
                performed.price(),
                performed.priceOverrideReason().orElse(null),
                performed.addedByHand(),
                performed.addedAt(),
                performed.savedVersion());
    }
}
