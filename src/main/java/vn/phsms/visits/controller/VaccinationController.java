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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.shared.CurrentActor;
import vn.phsms.visits.dto.VaccinateRequest;
import vn.phsms.visits.dto.VaccinationResponse;
import vn.phsms.visits.service.VaccinationService;

/** Vaccinations, as Veterinarians record them at a Visit and as they are read in the Vaccination Record of a Pet. */
@RestController
class VaccinationController {

    private final VaccinationService vaccinations;
    private final CurrentActor currentActor;

    VaccinationController(VaccinationService vaccinations, CurrentActor currentActor) {
        this.vaccinations = vaccinations;
        this.currentActor = currentActor;
    }

    /** Allowed until the Visit is completed. The Visit charges the Service of the Vaccine. */
    @PostMapping("/api/v1/visits/{id}/vaccinations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('VETERINARIAN')")
    VaccinationResponse vaccinate(@PathVariable UUID id, @Valid @RequestBody VaccinateRequest request) {
        return VaccinationResponse.of(
                vaccinations.vaccinate(currentActor.get(), id, request.vaccineId(), request.nextDueDate()));
    }

    /** The Vaccination Record of one of the signed-in Customer's own Pets, active or not, latest first. */
    @GetMapping("/api/v1/customers/me/pets/{id}/vaccinations")
    @PreAuthorize("hasRole('CUSTOMER')")
    List<VaccinationResponse> recordOfOwnPet(@PathVariable UUID id) {
        return vaccinations.recordOfOwnPet(currentActor.get().id(), id).stream()
                .map(VaccinationResponse::of)
                .toList();
    }

    /** The Vaccination Record of any Pet, active or not, latest first: staff of every Clinic read it. */
    @GetMapping("/api/v1/pets/{id}/vaccinations")
    @PreAuthorize("hasAnyRole('CUSTOMER_SERVICE_STAFF', 'VETERINARIAN')")
    List<VaccinationResponse> recordOfPet(@PathVariable UUID id) {
        return vaccinations.recordOfPet(id).stream()
                .map(VaccinationResponse::of)
                .toList();
    }
}
