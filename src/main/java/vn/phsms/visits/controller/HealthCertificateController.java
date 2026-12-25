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
import vn.phsms.visits.dto.IssueHealthCertificateRequest;
import vn.phsms.visits.dto.RevokeHealthCertificateRequest;
import vn.phsms.visits.dto.StaffHealthCertificateResponse;
import vn.phsms.visits.service.HealthCertificateService;

/** The Health Certificates of one Visit, as the Veterinarians of its Clinic issue and revoke them. */
@RestController
@RequestMapping("/api/v1/visits/{id}/health-certificates")
class HealthCertificateController {

    private final HealthCertificateService healthCertificates;
    private final CurrentActor currentActor;

    HealthCertificateController(HealthCertificateService healthCertificates, CurrentActor currentActor) {
        this.healthCertificates = healthCertificates;
        this.currentActor = currentActor;
    }

    /**
     * Allowed to any Veterinarian of the Clinic until the Visit is completed. The Visit charges the Service an Admin
     * chose for Health Certificates. Refused with visit-not-found, with visit-not-open, with pet-not-active, with
     * customer-name-not-given, with weight-not-recorded, with expiry-date-not-after-date-of-issue, with
     * health-certificate-service-not-chosen, and as adding that Service by hand is: with service-deactivated, and with
     * anesthesia-consent-missing.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('VETERINARIAN')")
    StaffHealthCertificateResponse issue(
            @PathVariable UUID id, @Valid @RequestBody IssueHealthCertificateRequest request) {
        return StaffHealthCertificateResponse.of(healthCertificates.issue(currentActor.get(), id, request.entries()));
    }

    /** Allowed to any Veterinarian of the Clinic, whoever issued it. It stays readable as revoked. */
    @PostMapping("/{healthCertificateId}/revoke")
    @PreAuthorize("hasRole('VETERINARIAN')")
    StaffHealthCertificateResponse revoke(
            @PathVariable UUID id,
            @PathVariable UUID healthCertificateId,
            @Valid @RequestBody RevokeHealthCertificateRequest request) {
        return StaffHealthCertificateResponse.of(
                healthCertificates.revoke(currentActor.get(), id, healthCertificateId, request.reason()));
    }
}
