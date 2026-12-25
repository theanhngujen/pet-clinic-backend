package vn.phsms.visits.controller;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.shared.CurrentActor;
import vn.phsms.visits.dto.VaccinateRequest;
import vn.phsms.visits.dto.VaccinationResponse;
import vn.phsms.visits.service.VaccinationService;

/** The Vaccinations of one Visit, as the Veterinarians of its Clinic record them. */
@RestController
@RequestMapping("/api/v1/visits/{id}/vaccinations")
class VaccinationController {

    private final VaccinationService vaccinations;
    private final CurrentActor currentActor;

    VaccinationController(VaccinationService vaccinations, CurrentActor currentActor) {
        this.vaccinations = vaccinations;
        this.currentActor = currentActor;
    }

    /**
     * Allowed until the Visit is completed. The Visit charges the Service of the Vaccine, so it needs what adding that
     * Service needs, such as an Anesthesia Consent for one that requires anesthesia.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('VETERINARIAN')")
    VaccinationResponse vaccinate(@PathVariable UUID id, @Valid @RequestBody VaccinateRequest request) {
        return VaccinationResponse.of(
                vaccinations.vaccinate(currentActor.get(), id, request.vaccineId(), request.nextDueDate()));
    }
}
