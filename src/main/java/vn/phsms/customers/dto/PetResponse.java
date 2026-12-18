package vn.phsms.customers.dto;

import java.time.LocalDate;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.customers.entity.Pet;
import vn.phsms.customers.entity.PetStatus;
import vn.phsms.customers.entity.Sex;
import vn.phsms.customers.entity.Species;

/**
 * A Pet as the API shows it. {@code breed}, {@code sex} and {@code dateOfBirth} are null until given. An edit sends
 * back the {@code version} it is based on.
 */
public record PetResponse(
        UUID id,
        UUID customerId,
        String name,
        Species species,
        @Nullable String breed,
        @Nullable Sex sex,
        @Nullable LocalDate dateOfBirth,
        PetStatus status,
        long version) {

    public static PetResponse of(Pet pet) {
        return new PetResponse(
                pet.id(),
                pet.customerId(),
                pet.name(),
                pet.species(),
                pet.breed().orElse(null),
                pet.sex().orElse(null),
                pet.dateOfBirth().orElse(null),
                pet.status(),
                pet.savedVersion());
    }
}
