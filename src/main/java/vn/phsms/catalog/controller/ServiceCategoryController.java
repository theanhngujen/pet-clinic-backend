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
import vn.phsms.catalog.dto.CreateServiceCategoryRequest;
import vn.phsms.catalog.dto.EditServiceCategoryRequest;
import vn.phsms.catalog.dto.ServiceCategoryResponse;
import vn.phsms.catalog.service.ServiceCategoryService;

/** Service Categories: everyone signed in may read them, as Customers pick one; only Admins may change them. */
@RestController
@RequestMapping("/api/v1/service-categories")
class ServiceCategoryController {

    private final ServiceCategoryService categories;

    ServiceCategoryController(ServiceCategoryService categories) {
        this.categories = categories;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    ResponseEntity<ServiceCategoryResponse> create(@Valid @RequestBody CreateServiceCategoryRequest request) {
        var category = categories.create(request.name(), Boolean.TRUE.equals(request.bookedByStaffOnly()));
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(category.id())
                .toUri();
        return ResponseEntity.created(location).body(ServiceCategoryResponse.of(category));
    }

    /** Every Service Category, active or not, ordered by name. */
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    List<ServiceCategoryResponse> list() {
        return categories.list().stream().map(ServiceCategoryResponse::of).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    ServiceCategoryResponse get(@PathVariable UUID id) {
        return ServiceCategoryResponse.of(categories.get(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    ServiceCategoryResponse edit(@PathVariable UUID id, @Valid @RequestBody EditServiceCategoryRequest request) {
        return ServiceCategoryResponse.of(
                categories.edit(id, request.name(), request.bookedByStaffOnly(), request.version()));
    }

    /** The Service Category stays readable, flagged inactive, and can no longer be booked. */
    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    ServiceCategoryResponse deactivate(@PathVariable UUID id) {
        return ServiceCategoryResponse.of(categories.deactivate(id));
    }
}
