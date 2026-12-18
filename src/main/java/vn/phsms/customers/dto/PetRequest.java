package vn.phsms.customers.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
import vn.phsms.customers.entity.PetDetails;
import vn.phsms.customers.entity.Sex;
import vn.phsms.customers.entity.Species;

/**
 * A Pet as a Customer or Customer Service Staff add it: its name and species, and, when known, its breed, sex
 * ({@code MALE} or {@code FEMALE}) and date of birth. A species other than {@code DOG} or {@code CAT} is refused with
 * species-not-supported, so clients can tell it apart from a malformed request.
 */
public record PetRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 32) String species,
        @Size(max = 100) @Nullable String breed,
        @Nullable Sex sex,
        @Nullable LocalDate dateOfBirth) {

    /** The Pet's details; fails with species-not-supported for a species other than a dog or a cat. */
    public PetDetails details() {
        return new PetDetails(name, Species.parse(species), breed, sex, dateOfBirth);
    }
}
