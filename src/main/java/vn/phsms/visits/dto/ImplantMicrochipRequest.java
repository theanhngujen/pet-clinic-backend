package vn.phsms.visits.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * The Microchip a Veterinarian implanted at the Visit: its number, as the scanner shows it. {@code replacementReason}
 * says why it replaces the one with another number that the Pet has: required then, and not kept otherwise.
 */
public record ImplantMicrochipRequest(
        @NotNull String number, @Nullable @Size(max = 500) String replacementReason) {}
