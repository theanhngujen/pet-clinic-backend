package vn.phsms.catalog.controller;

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
import vn.phsms.catalog.dto.CreateVaccineRequest;
import vn.phsms.catalog.dto.EditVaccineRequest;
import vn.phsms.catalog.dto.VaccineResponse;
import vn.phsms.catalog.service.VaccineService;

/** The Vaccine catalog: staff read it; only Admins change it. */
@RestController
@RequestMapping("/api/v1/vaccines")
class VaccineController {

    private final VaccineService vaccines;

    VaccineController(VaccineService vaccines) {
        this.vaccines = vaccines;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    ResponseEntity<VaccineResponse> create(@Valid @RequestBody CreateVaccineRequest request) {
        var vaccine = vaccines.create(
                request.name(), request.toSpecies(), request.nextDoseIntervalDays(), request.serviceId());
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(vaccine.id())
                .toUri();
        return ResponseEntity.created(location).body(VaccineResponse.of(vaccine));
    }

    /** Every Vaccine, of both species, active or not, ordered by name. */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'VETERINARIAN', 'CUSTOMER_SERVICE_STAFF')")
    List<VaccineResponse> list() {
        return vaccines.list().stream().map(VaccineResponse::of).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'VETERINARIAN', 'CUSTOMER_SERVICE_STAFF')")
    VaccineResponse get(@PathVariable UUID id) {
        return VaccineResponse.of(vaccines.get(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    VaccineResponse edit(@PathVariable UUID id, @Valid @RequestBody EditVaccineRequest request) {
        return VaccineResponse.of(vaccines.edit(
                id, request.name(), request.nextDoseIntervalDays(), request.serviceId(), request.version()));
    }

    /** The Vaccine stays readable, flagged inactive, and can no longer be given. */
    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    VaccineResponse deactivate(@PathVariable UUID id) {
        return VaccineResponse.of(vaccines.deactivate(id));
    }
}
