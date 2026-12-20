package vn.phsms.staff.controller;

import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.shared.CurrentActor;
import vn.phsms.staff.dto.VeterinarianResponse;
import vn.phsms.staff.service.StaffService;

/** The Veterinarians of one Clinic, whom Customer Service Staff assign to its Visits. */
@RestController
@RequestMapping("/api/v1/clinics/{id}/veterinarians")
class ClinicVeterinarianController {

    private final StaffService staff;
    private final CurrentActor currentActor;

    ClinicVeterinarianController(StaffService staff, CurrentActor currentActor) {
        this.staff = staff;
        this.currentActor = currentActor;
    }

    /** The Veterinarians who can be assigned: the active ones, ordered by username. */
    @GetMapping
    @PreAuthorize("hasRole('CUSTOMER_SERVICE_STAFF')")
    List<VeterinarianResponse> list(@PathVariable UUID id) {
        return staff.activeVeterinariansOf(currentActor.get(), id).stream()
                .map(VeterinarianResponse::of)
                .toList();
    }
}
