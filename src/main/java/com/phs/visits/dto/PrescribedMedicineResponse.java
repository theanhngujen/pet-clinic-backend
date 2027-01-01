package com.phs.visits.dto;

import com.phs.visits.entity.PrescribedMedicine;
import java.time.Instant;
import java.util.UUID;

/**
 * A line of the Prescription of a Visit, with the name the Medicine had then. The Clinic dispenses {@code quantity}
 * units and the Visit charges each at {@code unitPrice}, in whole VND.
 */
public record PrescribedMedicineResponse(
        UUID id,
        UUID visitId,
        UUID medicineId,
        String medicineName,
        String dosage,
        int quantity,
        long unitPrice,
        Instant prescribedAt) {

    public static PrescribedMedicineResponse of(PrescribedMedicine prescribed) {
        return new PrescribedMedicineResponse(
                prescribed.id(),
                prescribed.visitId(),
                prescribed.medicineId(),
                prescribed.medicineName(),
                prescribed.dosage(),
                prescribed.quantity(),
                prescribed.unitPrice(),
                prescribed.prescribedAt());
    }
}
