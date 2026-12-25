package vn.phsms.visits.controller;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.shared.CurrentActor;
import vn.phsms.visits.dto.EditSurgeryRequest;
import vn.phsms.visits.dto.FinishSurgeryRequest;
import vn.phsms.visits.dto.SurgeryResponse;
import vn.phsms.visits.service.SurgeryService;

/** The Surgeries of one Visit, as the Veterinarians of its Clinic record them. */
@RestController
@RequestMapping("/api/v1/visits/{id}/surgeries")
class SurgeryController {

    private final SurgeryService surgeries;
    private final CurrentActor currentActor;

    SurgeryController(SurgeryService surgeries, CurrentActor currentActor) {
        this.surgeries = surgeries;
        this.currentActor = currentActor;
    }

    /**
     * Allowed to any Veterinarian of the Clinic until the Visit is completed; they become the surgeon. It needs an
     * Anesthesia Consent first, or the decision of a Veterinarian to go on without one.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('VETERINARIAN')")
    SurgeryResponse start(@PathVariable UUID id) {
        return SurgeryResponse.of(surgeries.start(currentActor.get(), id));
    }

    /**
     * Allowed once to the surgeon until the Visit is completed; to any Veterinarian of the Clinic when the surgeon was
     * deactivated or moved to another one. The Visit cannot be completed before.
     */
    @PostMapping("/{surgeryId}/finish")
    @PreAuthorize("hasRole('VETERINARIAN')")
    SurgeryResponse finish(
            @PathVariable UUID id, @PathVariable UUID surgeryId, @Valid @RequestBody FinishSurgeryRequest request) {
        return SurgeryResponse.of(surgeries.finish(currentActor.get(), id, surgeryId, request.texts()));
    }

    /** Replaces the texts of a finished Surgery. Allowed to the same Veterinarians until the Visit is completed. */
    @PutMapping("/{surgeryId}")
    @PreAuthorize("hasRole('VETERINARIAN')")
    SurgeryResponse edit(
            @PathVariable UUID id, @PathVariable UUID surgeryId, @Valid @RequestBody EditSurgeryRequest request) {
        return SurgeryResponse.of(
                surgeries.edit(currentActor.get(), id, surgeryId, request.texts(), request.version()));
    }
}
