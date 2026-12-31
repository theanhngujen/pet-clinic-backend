package vn.phsms.visits.controller;

import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.visits.dto.VisitResponse;
import vn.phsms.visits.service.NamedVisitService;

/** A Pet's history, which staff of every Clinic and Admins read. */
@RestController
class PetVisitController {

    private final NamedVisitService namedVisits;

    PetVisitController(NamedVisitService namedVisits) {
        this.namedVisits = namedVisits;
    }

    /**
     * The Pet's Visits at every Clinic with their Medical Records, Internal Notes included, and their Surgeries, latest
     * started first.
     */
    @GetMapping("/api/v1/pets/{id}/visits")
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER_SERVICE_STAFF', 'VETERINARIAN')")
    List<VisitResponse> visitsOfPet(@PathVariable UUID id) {
        return namedVisits.ofPet(id).stream().map(VisitResponse::of).toList();
    }
}
