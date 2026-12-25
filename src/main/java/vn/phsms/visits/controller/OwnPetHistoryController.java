package vn.phsms.visits.controller;

import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.shared.CurrentActor;
import vn.phsms.visits.dto.PastVisitResponse;
import vn.phsms.visits.dto.PrescriptionResponse;
import vn.phsms.visits.service.OwnPetHistoryService;

/** The history of one of the signed-in Customer's own Pets, at every Clinic, deceased or no longer owned ones too. */
@RestController
@RequestMapping("/api/v1/customers/me/pets/{id}")
class OwnPetHistoryController {

    private final OwnPetHistoryService history;
    private final CurrentActor currentActor;

    OwnPetHistoryController(OwnPetHistoryService history, CurrentActor currentActor) {
        this.history = history;
        this.currentActor = currentActor;
    }

    /**
     * The completed Visits, latest first, with the diagnosis, the Services performed and the aftercare of their
     * Surgeries, without Internal Notes or anything else written about a Surgery.
     */
    @GetMapping("/visits")
    @PreAuthorize("hasRole('CUSTOMER')")
    List<PastVisitResponse> visits(@PathVariable UUID id) {
        return history.pastVisits(currentActor.get().id(), id).stream()
                .map(PastVisitResponse::of)
                .toList();
    }

    /** The Prescription of each Visit that has one, open Visits included, latest Visit first. */
    @GetMapping("/prescriptions")
    @PreAuthorize("hasRole('CUSTOMER')")
    List<PrescriptionResponse> prescriptions(@PathVariable UUID id) {
        return history.prescriptions(currentActor.get().id(), id).stream()
                .map(PrescriptionResponse::of)
                .toList();
    }
}
