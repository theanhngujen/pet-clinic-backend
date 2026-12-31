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
import vn.phsms.catalog.dto.CreateServiceRequest;
import vn.phsms.catalog.dto.EditServiceRequest;
import vn.phsms.catalog.dto.ServiceResponse;
import vn.phsms.catalog.service.ServiceService;

/** The Services of the price list: staff read them; only Admins change them. */
@RestController
@RequestMapping("/api/v1/services")
class ServiceController {

    private final ServiceService services;

    ServiceController(ServiceService services) {
        this.services = services;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    ResponseEntity<ServiceResponse> create(@Valid @RequestBody CreateServiceRequest request) {
        var service = services.create(
                request.serviceCategoryId(),
                request.name(),
                request.price(),
                request.toWeightTiers(),
                Boolean.TRUE.equals(request.requiresAnesthesia()));
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(service.id())
                .toUri();
        return ResponseEntity.created(location).body(ServiceResponse.of(service));
    }

    /** Every Service, active or not, ordered by name. */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'VETERINARIAN', 'CUSTOMER_SERVICE_STAFF')")
    List<ServiceResponse> list() {
        return services.list().stream().map(ServiceResponse::of).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'VETERINARIAN', 'CUSTOMER_SERVICE_STAFF')")
    ServiceResponse get(@PathVariable UUID id) {
        return ServiceResponse.of(services.get(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    ServiceResponse edit(@PathVariable UUID id, @Valid @RequestBody EditServiceRequest request) {
        return ServiceResponse.of(services.edit(
                id,
                request.serviceCategoryId(),
                request.name(),
                request.price(),
                request.toWeightTiers(),
                request.requiresAnesthesia(),
                request.version()));
    }

    /** The Service stays readable, flagged inactive, and can no longer be added to a Visit. */
    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    ServiceResponse deactivate(@PathVariable UUID id) {
        return ServiceResponse.of(services.deactivate(id));
    }
}
