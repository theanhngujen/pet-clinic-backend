package vn.phsms.visits.controller;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.shared.CurrentActor;
import vn.phsms.visits.dto.RecordWeightRequest;
import vn.phsms.visits.dto.VisitResponse;
import vn.phsms.visits.service.VisitService;

/** One Visit, as the staff of its Clinic reach it. */
@RestController
@RequestMapping("/api/v1/visits/{id}")
class VisitController {

    private final VisitService visits;
    private final CurrentActor currentActor;

    VisitController(VisitService visits, CurrentActor currentActor) {
        this.visits = visits;
        this.currentActor = currentActor;
    }

    /** Allowed until the Visit is completed; recording it again replaces the weight. */
    @PutMapping("/weight")
    @PreAuthorize("hasAnyRole('CUSTOMER_SERVICE_STAFF', 'VETERINARIAN')")
    VisitResponse recordWeight(@PathVariable UUID id, @Valid @RequestBody RecordWeightRequest request) {
        return VisitResponse.of(visits.recordWeight(currentActor.get(), id, request.weightKg(), request.version()));
    }

    /** Needs a recorded weight. The Appointment that started the Visit, if any, becomes Completed shortly after. */
    @PostMapping("/complete")
    @PreAuthorize("hasRole('CUSTOMER_SERVICE_STAFF')")
    VisitResponse complete(@PathVariable UUID id) {
        return VisitResponse.of(visits.complete(currentActor.get(), id));
    }
}
