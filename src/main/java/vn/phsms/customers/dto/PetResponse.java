package vn.phsms.customers.dto;

import java.net.URI;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.customers.entity.Pet;
import vn.phsms.customers.entity.PetStatus;
import vn.phsms.customers.entity.Sex;
import vn.phsms.shared.Species;

/**
 * A Pet as the API shows it. {@code breed}, {@code sex} and {@code dateOfBirth} are null until given. {@code photoUrl}
 * reads the photo without an access token for 15 minutes, and is null when the Pet has none. {@code microchip} is null
 * while none is on record. An edit sends back the {@code version} it is based on.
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
        @Nullable URI photoUrl,
        @Nullable MicrochipResponse microchip,
        long version) {

    /** Takes the name of the Clinic that implanted its Microchip, if one did, from these names by id. */
    public static PetResponse of(Pet pet, @Nullable URI photoUrl, Map<UUID, String> clinicNames) {
        return new PetResponse(
                pet.id(),
                pet.customerId(),
                pet.name(),
                pet.species(),
                pet.breed().orElse(null),
                pet.sex().orElse(null),
                pet.dateOfBirth().orElse(null),
                pet.status(),
                photoUrl,
                pet.microchip()
                        .map(microchip -> MicrochipResponse.of(microchip, clinicNames))
                        .orElse(null),
                pet.savedVersion());
    }
}
