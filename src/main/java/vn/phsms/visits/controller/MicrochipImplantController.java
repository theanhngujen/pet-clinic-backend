package vn.phsms.visits.controller;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.shared.CurrentActor;
import vn.phsms.visits.dto.ImplantMicrochipRequest;
import vn.phsms.visits.dto.MicrochipImplantResponse;
import vn.phsms.visits.service.MicrochipImplantService;

/** The Microchips implanted at one Visit, as the Veterinarians of its Clinic record them. */
@RestController
@RequestMapping("/api/v1/visits/{id}/microchip-implants")
class MicrochipImplantController {

    private final MicrochipImplantService implants;
    private final CurrentActor currentActor;

    MicrochipImplantController(MicrochipImplantService implants, CurrentActor currentActor) {
        this.implants = implants;
        this.currentActor = currentActor;
    }

    /**
     * Allowed to any Veterinarian of the Clinic until the Visit is completed. The Visit charges the Service an Admin
     * chose for implants. A Microchip staff recorded with this number, without a Visit, becomes the implant. Refused
     * with visit-not-found, with visit-not-open, with invalid-microchip-number, with pet-not-active, with
     * pet-already-has-microchip when a Visit implanted this number in the Pet already, with replacement-reason-required
     * when the Pet has another number, with duplicate-microchip while another active Pet has the number, with
     * concurrent-modification when another change of the Pet came first, with microchip-implant-service-not-chosen, and
     * as adding that Service by hand is: with service-deactivated, with weight-not-recorded, and with
     * anesthesia-consent-missing.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('VETERINARIAN')")
    MicrochipImplantResponse implant(@PathVariable UUID id, @Valid @RequestBody ImplantMicrochipRequest request) {
        return MicrochipImplantResponse.of(
                implants.implant(currentActor.get(), id, request.number(), request.replacementReason()));
    }
}
