package vn.phsms.catalog.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * The Service a kind of record is billed as from now on, with the {@code version} of the choice the Admin last read: a
 * choice based on an older version is refused with concurrent-modification. Without a {@code serviceId} the choice is
 * taken back, and such a record is refused until an Admin chooses again.
 */
public record ChooseBilledServiceRequest(
        @Nullable UUID serviceId, @NotNull Long version) {}
