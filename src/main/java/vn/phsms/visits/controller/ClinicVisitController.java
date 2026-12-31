package vn.phsms.visits.controller;

import jakarta.validation.Valid;
import java.time.LocalDate;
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
import vn.phsms.shared.CurrentActor;
import vn.phsms.visits.dto.StartVisitRequest;
import vn.phsms.visits.dto.VisitResponse;
import vn.phsms.visits.service.NamedVisitService;
import vn.phsms.visits.service.VisitService;

/** The Visits of one Clinic, as its own staff reach them and Admins read them. */
@RestController
@RequestMapping("/api/v1/clinics/{id}/visits")
class ClinicVisitController {

    private final VisitService visits;
    private final NamedVisitService namedVisits;
    private final CurrentActor currentActor;

    ClinicVisitController(VisitService visits, NamedVisitService namedVisits, CurrentActor currentActor) {
        this.visits = visits;
        this.namedVisits = namedVisits;
        this.currentActor = currentActor;
    }

    /** Starts a walk-in or an Emergency Visit; the check-in of an Appointment starts every other Visit. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER_SERVICE_STAFF')")
    VisitResponse start(@PathVariable UUID id, @Valid @RequestBody StartVisitRequest request) {
        return VisitResponse.of(visits.startWithoutAppointment(
                currentActor.get(), id, request.petId(), request.veterinarianId(), request.emergency()));
    }

    /** The Visits that started on this local date in Asia/Ho_Chi_Minh, open and completed, earliest started first. */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER_SERVICE_STAFF', 'VETERINARIAN')")
    List<VisitResponse> onDate(@PathVariable UUID id, @RequestParam LocalDate date) {
        return namedVisits.onDateAtClinic(currentActor.get(), id, date).stream()
                .map(VisitResponse::of)
                .toList();
    }

    /** The Pets that are still at the Clinic: its open Visits, earliest started first. */
    @GetMapping("/open")
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER_SERVICE_STAFF', 'VETERINARIAN')")
    List<VisitResponse> open(@PathVariable UUID id) {
        return namedVisits.openAtClinic(currentActor.get(), id).stream()
                .map(VisitResponse::of)
                .toList();
    }
}
