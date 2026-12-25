package vn.phsms.visits.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * The Microchip a Veterinarian implanted at the Visit: its number, as the scanner shows it. {@code replacementReason}
 * says why it replaces the one the Pet has: required then, and not kept for a Pet that has none.
 */
public record ImplantMicrochipRequest(
        @NotNull String number, @Nullable @Size(max = 500) String replacementReason) {}
