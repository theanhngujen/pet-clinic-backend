package vn.phsms.visits.controller;

import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.shared.CurrentActor;
import vn.phsms.visits.dto.OwnPetVisitResponse;
import vn.phsms.visits.service.VisitService;

/** The history of one of the signed-in Customer's own Pets. */
@RestController
class OwnPetVisitController {

    private final VisitService visits;
    private final CurrentActor currentActor;

    OwnPetVisitController(VisitService visits, CurrentActor currentActor) {
        this.visits = visits;
        this.currentActor = currentActor;
    }

    /** The Pet's completed Visits at every Clinic, latest started first, without Internal Notes. */
    @GetMapping("/api/v1/customers/me/pets/{id}/visits")
    @PreAuthorize("hasRole('CUSTOMER')")
    List<OwnPetVisitResponse> visitsOfOwnPet(@PathVariable UUID id) {
        return visits.completedOfOwnPet(currentActor.get().id(), id).stream()
                .map(OwnPetVisitResponse::of)
                .toList();
    }
}
