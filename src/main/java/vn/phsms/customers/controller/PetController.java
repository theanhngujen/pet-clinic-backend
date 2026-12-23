package vn.phsms.customers.controller;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import vn.phsms.customers.dto.EditPetRequest;
import vn.phsms.customers.dto.PetResponse;
import vn.phsms.customers.entity.Pet;
import vn.phsms.customers.service.PetService;

/** One Pet, as its Customer or Customer Service Staff at any Clinic reach it. */
@RestController
@RequestMapping(PetController.PET)
class PetController {

    static final String PET = "/api/v1/pets/{id}";

    private final PetService pets;
    private final PetResponses responses;

    PetController(PetService pets, PetResponses responses) {
        this.pets = pets;
        this.responses = responses;
    }

    /** Where a Pet added through another endpoint is read. */
    static URI locationOf(Pet pet) {
        return ServletUriComponentsBuilder.fromCurrentContextPath()
                .path(PET)
                .buildAndExpand(pet.id())
                .toUri();
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('CUSTOMER', 'CUSTOMER_SERVICE_STAFF')")
    PetResponse get(@PathVariable UUID id) {
        return responses.of(pets.get(id));
    }

    @PutMapping
    @PreAuthorize("hasAnyRole('CUSTOMER', 'CUSTOMER_SERVICE_STAFF')")
    PetResponse edit(@PathVariable UUID id, @Valid @RequestBody EditPetRequest request) {
        return responses.of(pets.edit(id, request.details(), request.version()));
    }

    /** The Pet stays on record for its history but leaves the active Pets, which booking and reminders use. */
    @PostMapping("/mark-deceased")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'CUSTOMER_SERVICE_STAFF')")
    PetResponse markDeceased(@PathVariable UUID id) {
        return responses.of(pets.markDeceased(id));
    }

    /** The Pet stays on record for its history but leaves the active Pets, which booking and reminders use. */
    @PostMapping("/mark-no-longer-owned")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'CUSTOMER_SERVICE_STAFF')")
    PetResponse markNoLongerOwned(@PathVariable UUID id) {
        return responses.of(pets.markNoLongerOwned(id));
    }
}
