package com.phs.visits.controller;

import com.phs.visits.dto.VisitResponse;
import com.phs.visits.service.NamedVisitService;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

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
