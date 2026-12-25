package vn.phsms.visits.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.shared.CurrentActor;
import vn.phsms.shared.PhotoUploadResponse;
import vn.phsms.shared.StartPhotoUploadRequest;
import vn.phsms.visits.dto.AnesthesiaConsentResponse;
import vn.phsms.visits.dto.RecordAnesthesiaConsentRequest;
import vn.phsms.visits.service.AnesthesiaConsentService;

/**
 * The Anesthesia Consents of one Visit, as the staff of its Clinic record them, and as staff of every Clinic and Admins
 * read them.
 */
@RestController
@RequestMapping("/api/v1/visits/{id}/anesthesia-consents")
class AnesthesiaConsentController {

    private final AnesthesiaConsentService anesthesiaConsents;
    private final CurrentActor currentActor;

    AnesthesiaConsentController(AnesthesiaConsentService anesthesiaConsents, CurrentActor currentActor) {
        this.anesthesiaConsents = anesthesiaConsents;
        this.currentActor = currentActor;
    }

    /** Gives a URL to upload the photo of the signed paper to object storage with, until the Visit is completed. */
    @PostMapping("/photo-uploads")
    @PreAuthorize("hasAnyRole('CUSTOMER_SERVICE_STAFF', 'VETERINARIAN')")
    PhotoUploadResponse startPhotoUpload(@PathVariable UUID id, @Valid @RequestBody StartPhotoUploadRequest request) {
        return PhotoUploadResponse.of(
                anesthesiaConsents.startPhotoUpload(currentActor.get(), id, request.type(), request.sizeBytes()));
    }

    /** Allowed until the Visit is completed; recording another one replaces the one in force, which stays readable. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CUSTOMER_SERVICE_STAFF', 'VETERINARIAN')")
    AnesthesiaConsentResponse record(
            @PathVariable UUID id, @Valid @RequestBody RecordAnesthesiaConsentRequest request) {
        return AnesthesiaConsentResponse.of(anesthesiaConsents.record(
                currentActor.get(), id, request.signerName(), request.signedAt(), request.photoId()));
    }

    /** The one in force first, then those it replaced, latest first. */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER_SERVICE_STAFF', 'VETERINARIAN')")
    List<AnesthesiaConsentResponse> list(@PathVariable UUID id) {
        return anesthesiaConsents.listAtVisit(id).stream()
                .map(AnesthesiaConsentResponse::of)
                .toList();
    }
}
