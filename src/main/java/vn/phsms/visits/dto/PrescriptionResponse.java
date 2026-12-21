package vn.phsms.visits.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import vn.phsms.visits.service.OwnPetHistoryService.Prescription;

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
                prescription.medicines().stream()
                        .map(prescribed -> new MedicineItem(
                                prescribed.medicineId(),
                                prescribed.medicineName(),
                                prescribed.dosage(),
                                prescribed.quantity()))
                        .toList());
    }

    /** A Medicine of the Prescription and the units dispensed. */
    public record MedicineItem(UUID medicineId, String medicineName, String dosage, int quantity) {}
}
