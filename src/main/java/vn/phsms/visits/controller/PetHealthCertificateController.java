package vn.phsms.visits.controller;

import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.shared.CurrentActor;
import vn.phsms.visits.dto.HealthCertificateResponse;
import vn.phsms.visits.dto.StaffHealthCertificateResponse;
import vn.phsms.visits.service.HealthCertificateService;

/** The Health Certificates of a Pet, issued at every Clinic. */
@RestController
class PetHealthCertificateController {

    private final HealthCertificateService healthCertificates;
    private final CurrentActor currentActor;

    PetHealthCertificateController(HealthCertificateService healthCertificates, CurrentActor currentActor) {
        this.healthCertificates = healthCertificates;
        this.currentActor = currentActor;
    }

    /** Those of one of the signed-in Customer's own Pets, active or not, latest first, as soon as they are issued. */
    @GetMapping("/api/v1/customers/me/pets/{id}/health-certificates")
    @PreAuthorize("hasRole('CUSTOMER')")
    List<HealthCertificateResponse> ofOwnPet(@PathVariable UUID id) {
        return healthCertificates.ofOwnPet(currentActor.get().id(), id).stream()
                .map(HealthCertificateResponse::of)
                .toList();
    }

    /** Those of any Pet, active or not, latest first: staff of every Clinic and Admins read them. */
    @GetMapping("/api/v1/pets/{id}/health-certificates")
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER_SERVICE_STAFF', 'VETERINARIAN')")
    List<StaffHealthCertificateResponse> ofPet(@PathVariable UUID id) {
        return healthCertificates.ofPet(id).stream()
                .map(StaffHealthCertificateResponse::of)
                .toList();
    }
}
