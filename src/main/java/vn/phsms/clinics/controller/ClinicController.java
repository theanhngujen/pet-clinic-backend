package vn.phsms.clinics.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import vn.phsms.clinics.dto.ClinicResponse;
import vn.phsms.clinics.dto.CreateClinicRequest;
import vn.phsms.clinics.dto.EditClinicRequest;
import vn.phsms.clinics.service.ClinicService;

/** Clinics: every staff member may read them, Customers may list the active ones; only Admins may change them. */
@RestController
@RequestMapping("/api/v1/clinics")
class ClinicController {

    private final ClinicService clinics;

    ClinicController(ClinicService clinics) {
        this.clinics = clinics;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    ResponseEntity<ClinicResponse> create(@Valid @RequestBody CreateClinicRequest request) {
        var clinic = clinics.create(request.name(), request.address(), request.phone());
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(clinic.id())
                .toUri();
        return ResponseEntity.created(location).body(ClinicResponse.of(clinic));
    }

    /** The Clinics ordered by name: every one for staff, active or not, and only the active ones for Customers. */
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    List<ClinicResponse> list() {
        return clinics.list().stream().map(ClinicResponse::of).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'VETERINARIAN', 'CUSTOMER_SERVICE_STAFF')")
    ClinicResponse get(@PathVariable UUID id) {
        return ClinicResponse.of(clinics.get(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    ClinicResponse edit(@PathVariable UUID id, @Valid @RequestBody EditClinicRequest request) {
        return ClinicResponse.of(
                clinics.edit(id, request.name(), request.address(), request.phone(), request.version()));
    }

    /** The Clinic stays readable, flagged inactive, and accepts no more Appointments. */
    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    ClinicResponse deactivate(@PathVariable UUID id) {
        return ClinicResponse.of(clinics.deactivate(id));
    }
}
