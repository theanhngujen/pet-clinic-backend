package vn.phsms.catalog.dto;

import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.catalog.entity.AutomaticBilling;

/**
 * The Service a kind of record is billed as. {@code serviceId} is null while none is chosen. Choosing another one sends
 * back the {@code version} it is based on.
 */
public record AutomaticBillingResponse(@Nullable UUID serviceId, long version) {

    public static AutomaticBillingResponse of(AutomaticBilling billing) {
        return new AutomaticBillingResponse(billing.serviceId().orElse(null), billing.savedVersion());
    }
}
