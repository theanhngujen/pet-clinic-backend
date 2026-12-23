package vn.phsms.customers.controller;

import java.util.List;
import org.springframework.stereotype.Component;
import vn.phsms.customers.dto.PetResponse;
import vn.phsms.customers.entity.Pet;
import vn.phsms.customers.service.PetPhotoService;

/** Shows Pets with a URL to read their photo from, the same at every endpoint. */
@Component
class PetResponses {

    private final PetPhotoService photos;

    PetResponses(PetPhotoService photos) {
        this.photos = photos;
    }

    PetResponse of(Pet pet) {
        return PetResponse.of(pet, photos.urlOf(pet).orElse(null));
    }

    List<PetResponse> of(List<Pet> pets) {
        return pets.stream().map(this::of).toList();
    }
}
