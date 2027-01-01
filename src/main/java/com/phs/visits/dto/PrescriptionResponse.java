package com.phs.visits.dto;

import com.phs.visits.entity.PrescribedMedicine;
import com.phs.visits.service.OwnPetHistoryService.Prescription;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The Prescription of one Visit as the Customer of its Pet sees it: when and where it was written, and how to give each
 * Medicine, with the names they had then.
 */
public record PrescriptionResponse(
        UUID visitId, UUID clinicId, String clinicName, Instant visitStartedAt, List<MedicineItem> medicines) {

    public static PrescriptionResponse of(Prescription prescription) {
        var visit = prescription.visit();
        return new PrescriptionResponse(
                visit.id(),
                visit.clinicId(),
                prescription.clinicName(),
                visit.startedAt(),
                prescription.medicines().stream().map(MedicineItem::of).toList());
    }

    /** A Medicine of the Prescription and the units dispensed. */
    public record MedicineItem(UUID medicineId, String medicineName, String dosage, int quantity) {

        static MedicineItem of(PrescribedMedicine prescribed) {
            return new MedicineItem(
                    prescribed.medicineId(), prescribed.medicineName(), prescribed.dosage(), prescribed.quantity());
        }
    }
}
