package vn.phsms.customers.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.customers.dto.CorrectMicrochipNumberRequest;
import vn.phsms.customers.dto.EarlierMicrochipNumberResponse;
import vn.phsms.customers.dto.PetResponse;
import vn.phsms.customers.dto.RecordMicrochipRequest;
import vn.phsms.customers.entity.MicrochipNumber;
import vn.phsms.customers.service.MicrochipService;
import vn.phsms.shared.CurrentActor;

/**
 * The Microchips of Pets, as Customer Service Staff and Veterinarians at any Clinic record and correct them, and as
 * they and Admins find Pets by them.
 */
@RestController
@RequestMapping("/api/v1/pets")
class MicrochipController {

    private final MicrochipService microchips;
    private final PetResponses responses;
    private final CurrentActor currentActor;

    MicrochipController(MicrochipService microchips, PetResponses responses, CurrentActor currentActor) {
        this.microchips = microchips;
        this.responses = responses;
        this.currentActor = currentActor;
    }

    /**
     * The Pets that carry the Microchip with this number: the active one, if any, then those no longer active, latest
     * added first. Several do once a Customer no longer owns the Pet and another one added it, since a Pet never moves
     * to another Customer. Refused with invalid-microchip-number.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER_SERVICE_STAFF', 'VETERINARIAN')")
    List<PetResponse> findByNumber(@RequestParam String microchipNumber) {
        return responses.of(microchips.findPets(new MicrochipNumber(microchipNumber)));
    }

    /**
     * Records the Microchip an active Pet already carries, without a Visit. Refused with invalid-microchip-number, with
     * pet-not-found, with pet-not-active, with pet-already-has-microchip, whose number only a correction or an implant
     * at a Visit changes, with implantation-date-in-future, with concurrent-modification when another change of the Pet
     * came first, and with duplicate-microchip while another active Pet has the number.
     */
    @PostMapping("/{id}/microchip")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CUSTOMER_SERVICE_STAFF', 'VETERINARIAN')")
    PetResponse record(@PathVariable UUID id, @Valid @RequestBody RecordMicrochipRequest request) {
        return responses.of(microchips.record(
                id,
                new MicrochipNumber(request.number()),
                request.implantedOn(),
                currentActor.get().id()));
    }

    /**
     * Gives the Microchip of an active Pet its correct number; the earlier one stays readable, with the reason. The
     * Services of the Visit it was implanted at stay. The number it already has changes nothing. Refused with
     * invalid-microchip-number, with pet-not-found, with pet-not-active, with pet-has-no-microchip, with
     * concurrent-modification, and with duplicate-microchip while another active Pet has the number.
     */
    @PostMapping("/{id}/microchip/correct")
    @PreAuthorize("hasAnyRole('CUSTOMER_SERVICE_STAFF', 'VETERINARIAN')")
    PetResponse correctNumber(@PathVariable UUID id, @Valid @RequestBody CorrectMicrochipNumberRequest request) {
        return responses.of(microchips.correctNumber(
                id,
                new MicrochipNumber(request.number()),
                request.reason(),
                request.version(),
                currentActor.get().id()));
    }

    /**
     * The numbers the Microchip of the Pet had before they were corrected or an implant replaced it, latest replaced
     * first. Refused with pet-not-found.
     */
    @GetMapping("/{id}/microchip/earlier-numbers")
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER_SERVICE_STAFF', 'VETERINARIAN')")
    List<EarlierMicrochipNumberResponse> earlierNumbers(@PathVariable UUID id) {
        return microchips.earlierNumbersOf(id).stream()
                .map(EarlierMicrochipNumberResponse::of)
                .toList();
    }
}
