package vn.phsms.catalog.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import vn.phsms.shared.Species;

/**
 * A new Vaccine as an Admin creates it: its name, the species it is for, the days from a Vaccination to the Next Due
 * Date it suggests, and the Service its Vaccinations are billed as. A species other than {@code DOG} or {@code CAT} is
 * refused with species-not-supported.
 */
public record CreateVaccineRequest(
        @NotBlank @Size(max = 200) String name,
        @NotBlank @Size(max = 32) String species,
        @NotNull @Positive @Max(36_500) Integer nextDoseIntervalDays,
        @NotNull UUID serviceId) {

    /** The species; fails with species-not-supported for one other than a dog or a cat. */
    public Species toSpecies() {
        return Species.parse(species);
    }
}
