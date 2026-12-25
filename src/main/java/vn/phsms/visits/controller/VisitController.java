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
import vn.phsms.visits.dto.AddAddendumRequest;
import vn.phsms.visits.dto.GoOnWithoutAnesthesiaConsentRequest;
import vn.phsms.visits.dto.RecordWeightRequest;
import vn.phsms.visits.dto.VisitResponse;
import vn.phsms.visits.dto.WriteMedicalRecordRequest;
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

    /** Allowed to the Veterinarian assigned to the Visit until it is completed, which locks the Medical Record. */
    @PutMapping("/medical-record")
    @PreAuthorize("hasRole('VETERINARIAN')")
    VisitResponse writeMedicalRecord(@PathVariable UUID id, @Valid @RequestBody WriteMedicalRecordRequest request) {
        return VisitResponse.of(
                visits.writeMedicalRecord(currentActor.get(), id, request.medicalRecord(), request.version()));
    }

    /**
     * Allowed once to any Veterinarian of the Clinic until the Visit is completed, while it has no Anesthesia Consent.
     * Surgeries and Services that require anesthesia are accepted from then on.
     */
    @PostMapping("/go-on-without-anesthesia-consent")
    @PreAuthorize("hasRole('VETERINARIAN')")
    VisitResponse goOnWithoutAnesthesiaConsent(
            @PathVariable UUID id, @Valid @RequestBody GoOnWithoutAnesthesiaConsentRequest request) {
        return VisitResponse.of(visits.goOnWithoutAnesthesiaConsent(currentActor.get(), id, request.reason()));
    }

    /** Allowed to any Veterinarian of the Clinic once the Visit is completed. Answers the Visit with every Addendum. */
    @PostMapping("/addenda")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('VETERINARIAN')")
    VisitResponse addAddendum(@PathVariable UUID id, @Valid @RequestBody AddAddendumRequest request) {
        return VisitResponse.of(visits.addAddendum(currentActor.get(), id, request.text()));
    }

    /**
     * Needs a recorded weight, and every Surgery finished. The Appointment that started the Visit, if any, becomes
     * Completed shortly after.
     */
    @PostMapping("/complete")
    @PreAuthorize("hasRole('CUSTOMER_SERVICE_STAFF')")
    VisitResponse complete(@PathVariable UUID id) {
        return VisitResponse.of(visits.complete(currentActor.get(), id));
    }
}
