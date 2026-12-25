package vn.phsms.customers.controller;

import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import vn.phsms.clinics.ClinicsFacade;
import vn.phsms.customers.dto.PetResponse;
import vn.phsms.customers.entity.Microchip;
import vn.phsms.customers.entity.Pet;
import vn.phsms.customers.service.PetPhotoService;

/**
 * Shows Pets with a URL to read their photo from and the name of the Clinic that implanted their Microchip, the same at
 * every endpoint.
 */
@Component
class PetResponses {

    private final PetPhotoService photos;
    private final ClinicsFacade clinics;

    PetResponses(PetPhotoService photos, ClinicsFacade clinics) {
        this.photos = photos;
        this.clinics = clinics;
    }

    PetResponse of(Pet pet) {
        return of(List.of(pet)).getFirst();
    }

    List<PetResponse> of(List<Pet> pets) {
        var clinicNames = clinics.clinicNames(pets.stream()
                .flatMap(pet -> pet.microchip().flatMap(Microchip::clinicId).stream())
                .collect(Collectors.toSet()));
        return pets.stream()
                .map(pet -> PetResponse.of(pet, photos.urlOf(pet).orElse(null), clinicNames))
                .toList();
    }
}
