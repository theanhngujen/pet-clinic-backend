package vn.phsms.visits.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.shared.CurrentActor;
import vn.phsms.visits.dto.AddServiceRequest;
import vn.phsms.visits.dto.OverridePriceRequest;
import vn.phsms.visits.dto.RemovedServiceResponse;
import vn.phsms.visits.dto.ServicePerformedResponse;
import vn.phsms.visits.service.ServicePerformedService;

/** The Services performed at one Visit, as the staff of its Clinic reach them and Admins read them. */
@RestController
@RequestMapping("/api/v1/visits/{id}/services")
class ServicePerformedController {

    private final ServicePerformedService servicesPerformed;
    private final CurrentActor currentActor;

    ServicePerformedController(ServicePerformedService servicesPerformed, CurrentActor currentActor) {
        this.servicesPerformed = servicesPerformed;
        this.currentActor = currentActor;
    }

    /**
     * Allowed until the Visit is completed. A Service priced by Weight Tiers takes the price for the weight recorded at
     * the Visit, so the weight comes first. One that requires anesthesia needs an Anesthesia Consent first, or the
     * decision of a Veterinarian to go on without one.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CUSTOMER_SERVICE_STAFF', 'VETERINARIAN')")
    ServicePerformedResponse add(@PathVariable UUID id, @Valid @RequestBody AddServiceRequest request) {
        return ServicePerformedResponse.of(servicesPerformed.add(currentActor.get(), id, request.serviceId()));
    }

    /** Allowed until the Visit is completed; overriding it again replaces the price and the reason. */
    @PutMapping("/{servicePerformedId}/price")
    @PreAuthorize("hasRole('VETERINARIAN')")
    ServicePerformedResponse overridePrice(
            @PathVariable UUID id,
            @PathVariable UUID servicePerformedId,
            @Valid @RequestBody OverridePriceRequest request) {
        return ServicePerformedResponse.of(servicesPerformed.overridePrice(
                currentActor.get(), id, servicePerformedId, request.price(), request.reason(), request.version()));
    }

    /**
     * Allowed until the Visit is completed, for one added by mistake or not done after all. One that came with another
     * record, such as a Vaccination, is not removed by itself.
     */
    @DeleteMapping("/{servicePerformedId}")
    @PreAuthorize("hasAnyRole('CUSTOMER_SERVICE_STAFF', 'VETERINARIAN')")
    RemovedServiceResponse remove(@PathVariable UUID id, @PathVariable UUID servicePerformedId) {
        return RemovedServiceResponse.of(servicesPerformed.remove(currentActor.get(), id, servicePerformedId));
    }

    /** In the order they were added. */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER_SERVICE_STAFF', 'VETERINARIAN')")
    List<ServicePerformedResponse> list(@PathVariable UUID id) {
        return servicesPerformed.listAtVisit(currentActor.get(), id).stream()
                .map(ServicePerformedResponse::of)
                .toList();
    }
}
