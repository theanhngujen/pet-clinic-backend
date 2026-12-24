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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.shared.CurrentActor;
import vn.phsms.visits.dto.PrescribeRequest;
import vn.phsms.visits.dto.PrescribedMedicineResponse;
import vn.phsms.visits.service.PrescriptionService;

/**
 * The Prescription of one Visit: the Medicines dispensed with their dosage, as the staff of its Clinic reach it and
 * Admins read it.
 */
@RestController
@RequestMapping("/api/v1/visits/{id}/prescription/medicines")
class PrescriptionController {

    private final PrescriptionService prescriptions;
    private final CurrentActor currentActor;

    PrescriptionController(PrescriptionService prescriptions, CurrentActor currentActor) {
        this.prescriptions = prescriptions;
        this.currentActor = currentActor;
    }

    /** Allowed until the Visit is completed. The Visit charges the Medicine dispensed. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('VETERINARIAN')")
    PrescribedMedicineResponse prescribe(@PathVariable UUID id, @Valid @RequestBody PrescribeRequest request) {
        return PrescribedMedicineResponse.of(prescriptions.prescribe(
                currentActor.get(), id, request.medicineId(), request.dosage(), request.quantity()));
    }

    /** In the order it was written. */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER_SERVICE_STAFF', 'VETERINARIAN')")
    List<PrescribedMedicineResponse> list(@PathVariable UUID id) {
        return prescriptions.listAtVisit(currentActor.get(), id).stream()
                .map(PrescribedMedicineResponse::of)
                .toList();
    }
}
