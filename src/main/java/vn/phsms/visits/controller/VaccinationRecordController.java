package vn.phsms.visits.controller;

import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.shared.CurrentActor;
import vn.phsms.visits.dto.VaccinationResponse;
import vn.phsms.visits.service.VaccinationRecordService;

/** The Vaccination Record of a Pet: its Vaccinations at every Clinic. */
@RestController
class VaccinationRecordController {

    private final VaccinationRecordService records;
    private final CurrentActor currentActor;

    VaccinationRecordController(VaccinationRecordService records, CurrentActor currentActor) {
        this.records = records;
        this.currentActor = currentActor;
    }

    /** The Vaccination Record of one of the signed-in Customer's own Pets, active or not, latest first. */
    @GetMapping("/api/v1/customers/me/pets/{id}/vaccinations")
    @PreAuthorize("hasRole('CUSTOMER')")
    List<VaccinationResponse> ofOwnPet(@PathVariable UUID id) {
        return records.ofOwnPet(currentActor.get().id(), id).stream()
                .map(VaccinationResponse::of)
                .toList();
    }

    /** The Vaccination Record of any Pet, active or not, latest first: staff of every Clinic and Admins read it. */
    @GetMapping("/api/v1/pets/{id}/vaccinations")
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER_SERVICE_STAFF', 'VETERINARIAN')")
    List<VaccinationResponse> ofPet(@PathVariable UUID id) {
        return records.ofPet(id).stream().map(VaccinationResponse::of).toList();
    }
}
