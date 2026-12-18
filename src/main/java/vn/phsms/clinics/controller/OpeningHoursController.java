package vn.phsms.clinics.controller;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.clinics.dto.OpeningHoursResponse;
import vn.phsms.clinics.dto.SetOpeningHoursRequest;
import vn.phsms.clinics.service.ClinicService;

/** A Clinic's Opening Hours: every staff member may read them; only Admins may set them. */
@RestController
@RequestMapping("/api/v1/clinics/{id}/opening-hours")
class OpeningHoursController {

    private final ClinicService clinics;

    OpeningHoursController(ClinicService clinics) {
        this.clinics = clinics;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'VETERINARIAN', 'CUSTOMER_SERVICE_STAFF')")
    OpeningHoursResponse get(@PathVariable UUID id) {
        return OpeningHoursResponse.of(clinics.getWithOpeningHours(id));
    }

    /** Replaces the Opening Hours of every day of the week; the days left out are closed. */
    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    OpeningHoursResponse set(@PathVariable UUID id, @Valid @RequestBody SetOpeningHoursRequest request) {
        return OpeningHoursResponse.of(clinics.setOpeningHours(id, request.openingHours(), request.version()));
    }
}
