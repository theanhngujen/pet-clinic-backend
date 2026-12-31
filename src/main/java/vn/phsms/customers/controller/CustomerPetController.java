package vn.phsms.customers.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.customers.dto.PetRequest;
import vn.phsms.customers.dto.PetResponse;
import vn.phsms.customers.service.PetService;

/**
 * The Pets of any Customer, with or without the app, as Customer Service Staff at any Clinic serve them and Admins read
 * them.
 */
@RestController
@RequestMapping("/api/v1/customers/{customerId}/pets")
class CustomerPetController {

    private final PetService pets;
    private final PetResponses responses;

    CustomerPetController(PetService pets, PetResponses responses) {
        this.pets = pets;
        this.responses = responses;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER_SERVICE_STAFF')")
    ResponseEntity<PetResponse> add(@PathVariable UUID customerId, @Valid @RequestBody PetRequest request) {
        var pet = pets.addToCustomer(customerId, request.details());
        return ResponseEntity.created(PetController.locationOf(pet)).body(responses.of(pet));
    }

    /** The Customer's active Pets: deceased Pets and those they no longer own are left out. */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER_SERVICE_STAFF')")
    List<PetResponse> list(@PathVariable UUID customerId) {
        return responses.of(pets.listOfCustomer(customerId));
    }
}
