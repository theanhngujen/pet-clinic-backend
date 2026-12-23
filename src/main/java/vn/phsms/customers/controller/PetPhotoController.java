package vn.phsms.customers.controller;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.customers.dto.AttachPhotoRequest;
import vn.phsms.customers.dto.PetResponse;
import vn.phsms.customers.dto.PhotoUploadResponse;
import vn.phsms.customers.dto.StartPhotoUploadRequest;
import vn.phsms.customers.service.PetPhotoService;

/** The photo of one Pet, as its Customer or Customer Service Staff at any Clinic give it. */
@RestController
@RequestMapping(PetController.PET)
class PetPhotoController {

    private final PetPhotoService photos;
    private final PetResponses responses;

    PetPhotoController(PetPhotoService photos, PetResponses responses) {
        this.photos = photos;
        this.responses = responses;
    }

    /**
     * Gives a URL to upload the photo to object storage with. The Pet keeps its photo until the new one is attached.
     */
    @PostMapping("/photo-uploads")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'CUSTOMER_SERVICE_STAFF')")
    PhotoUploadResponse startUpload(@PathVariable UUID id, @Valid @RequestBody StartPhotoUploadRequest request) {
        return PhotoUploadResponse.of(photos.startUpload(id, request.type(), request.sizeBytes()));
    }

    /** Shows the uploaded photo for the Pet; refused with photo-not-uploaded until it is uploaded. */
    @PutMapping("/photo")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'CUSTOMER_SERVICE_STAFF')")
    PetResponse attach(@PathVariable UUID id, @Valid @RequestBody AttachPhotoRequest request) {
        return responses.of(photos.attach(id, request.photoId(), request.version()));
    }
}
