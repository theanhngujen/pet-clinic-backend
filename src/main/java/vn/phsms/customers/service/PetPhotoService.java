package vn.phsms.customers.service;

import java.net.URI;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import vn.phsms.customers.entity.Pet;
import vn.phsms.shared.DomainException;
import vn.phsms.shared.PhotoStorage;
import vn.phsms.shared.PhotoType;
import vn.phsms.shared.PhotoUpload;

/**
 * The photos of Pets, for whoever reaches the Pet through {@link PetService}. No transaction is open here, because
 * object storage may be slow to answer.
 */
@Service
public class PetPhotoService {

    private final PetService pets;
    private final PhotoStorage storage;

    PetPhotoService(PetService pets, PhotoStorage storage) {
        this.pets = pets;
        this.storage = storage;
    }

    /** Lets the client upload a photo of this type and size for the Pet, which shows it once it is attached. */
    public PhotoUpload startUpload(UUID petId, PhotoType type, long sizeBytes) {
        var pet = pets.get(petId);
        var photoId = UUID.randomUUID();
        return new PhotoUpload(photoId, storage.uploadUrl(keyOf(pet, photoId), type, sizeBytes));
    }

    /**
     * Makes the uploaded photo the Pet's photo, if {@code expectedVersion} is still the Pet's own; fails with
     * photo-not-uploaded when no photo with this id was uploaded for this Pet.
     */
    public Pet attach(UUID petId, UUID photoId, long expectedVersion) {
        var key = keyOf(pets.get(petId), photoId);
        if (!storage.contains(key)) {
            throw new DomainException(
                    "photo-not-uploaded",
                    HttpStatus.CONFLICT,
                    "No photo with the id " + photoId + " was uploaded for the Pet " + petId);
        }
        return pets.attachPhoto(petId, key, expectedVersion);
    }

    /** A short-lived URL to read the Pet's photo from; empty when it has none. */
    public Optional<URI> urlOf(Pet pet) {
        return pet.photoKey().map(storage::readUrl);
    }

    /** Names the Pet, so a photo uploaded for one Pet is never found for another. */
    private static String keyOf(Pet pet, UUID photoId) {
        return "pets/" + pet.id() + "/" + photoId;
    }
}
