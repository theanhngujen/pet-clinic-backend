package vn.phsms.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * The new name and interval to the next dose of a Vaccine, with the {@code version} the Admin last read: an edit based
 * on an older version is refused with concurrent-modification. The species is fixed once the Vaccine is created, so
 * Vaccinations already given keep the species they were given to.
 */
public record EditVaccineRequest(
        @NotBlank @Size(max = 200) String name,
        @NotNull @Positive Integer nextDoseIntervalDays,
        @NotNull Long version) {}
