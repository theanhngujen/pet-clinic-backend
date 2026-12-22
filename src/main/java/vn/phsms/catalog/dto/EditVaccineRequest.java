package vn.phsms.catalog.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * The new name, interval to the next dose and Service of a Vaccine, with the {@code version} the Admin last read: an
 * edit based on an older version is refused with concurrent-modification. The species is fixed once the Vaccine is
 * created, so Vaccinations already given keep the species they were given to.
 */
public record EditVaccineRequest(
        @NotBlank @Size(max = 200) String name,
        @NotNull @Positive @Max(36_500) Integer nextDoseIntervalDays,
        @NotNull UUID serviceId,
        @NotNull Long version) {}
