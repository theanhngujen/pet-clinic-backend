package vn.phsms.customers.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The correct number of the Microchip a Pet carries and why the one on record is wrong, with the {@code version} of the
 * Pet last read: a correction based on an older version is refused with concurrent-modification.
 */
public record CorrectMicrochipNumberRequest(
        @NotNull String number,
        @NotBlank @Size(max = 500) String reason,
        @NotNull Long version) {}
