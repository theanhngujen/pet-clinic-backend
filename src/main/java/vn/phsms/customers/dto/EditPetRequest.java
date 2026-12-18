package vn.phsms.customers.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
import vn.phsms.customers.entity.PetDetails;
import vn.phsms.customers.entity.Sex;
import vn.phsms.customers.entity.Species;

/**
 * A Pet's new details, with the {@code version} last read: an edit based on an older version is refused with
 * concurrent-modification. A detail left out is cleared. A species other than {@code DOG} or {@code CAT} is refused
 * with species-not-supported.
 */
public record EditPetRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 32) String species,
        @Size(max = 100) @Nullable String breed,
        @Nullable Sex sex,
        @Nullable LocalDate dateOfBirth,
        @NotNull Long version) {

    /** The Pet's details; fails with species-not-supported for a species other than a dog or a cat. */
    public PetDetails details() {
        return new PetDetails(name, Species.parse(species), breed, sex, dateOfBirth);
    }
}
