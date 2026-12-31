package vn.phsms.customers.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.customers.dto.PetRequest;
import vn.phsms.customers.dto.PetResponse;
import vn.phsms.customers.service.PetService;
import vn.phsms.shared.CurrentActor;

/** The signed-in Customer's own Pets. */
@RestController
@RequestMapping("/api/v1/customers/me/pets")
class OwnPetController {

    private final PetService pets;
    private final PetResponses responses;
    private final CurrentActor currentActor;

    OwnPetController(PetService pets, PetResponses responses, CurrentActor currentActor) {
        this.pets = pets;
        this.responses = responses;
        this.currentActor = currentActor;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER')")
    ResponseEntity<PetResponse> add(@Valid @RequestBody PetRequest request) {
        var pet = pets.addOwn(currentActor.get().id(), request.details());
        return ResponseEntity.created(PetController.locationOf(pet)).body(responses.of(pet));
    }

    /** The Customer's active Pets: deceased Pets and those they no longer own are left out. */
    @GetMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    List<PetResponse> list() {
        return responses.of(pets.listOwn(currentActor.get().id()));
    }
}
