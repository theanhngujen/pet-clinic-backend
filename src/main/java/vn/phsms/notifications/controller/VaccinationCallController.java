package vn.phsms.notifications.controller;

import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.notifications.dto.VaccinationCallResponse;
import vn.phsms.notifications.service.VaccinationCallService;
import vn.phsms.shared.CurrentActor;

/** The Customers whom the Customer Service Staff of a Clinic phone about a Next Due Date. */
@RestController
@RequestMapping("/api/v1/clinics/{id}/vaccination-calls")
class VaccinationCallController {

    private final VaccinationCallService calls;
    private final CurrentActor currentActor;

    VaccinationCallController(VaccinationCallService calls, CurrentActor currentActor) {
        this.calls = calls;
        this.currentActor = currentActor;
    }

    /**
     * The Pets this Clinic vaccinated whose Next Due Date is today or within a week and whose Customer has no Customer
     * Account or no device for notifications, earliest due first.
     */
    @GetMapping
    @PreAuthorize("hasRole('CUSTOMER_SERVICE_STAFF')")
    List<VaccinationCallResponse> list(@PathVariable UUID id) {
        return calls.atClinic(currentActor.get(), id).stream()
                .map(VaccinationCallResponse::of)
                .toList();
    }
}
