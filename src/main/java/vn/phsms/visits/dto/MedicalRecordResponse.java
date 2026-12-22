package vn.phsms.visits.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.visits.dto.PrescriptionResponse.MedicineItem;
import vn.phsms.visits.service.NamedVisit;

/**
 * The Medical Record of a Visit as staff see it, Internal Note included. Each written part is null until it is written.
 * {@code prescription} is empty until a Medicine is prescribed. {@code addenda} are in the order they were added; there
 * are none until the Visit is completed.
 */
public record MedicalRecordResponse(
        @Nullable String symptoms,
        @Nullable String diagnosis,
        @Nullable String treatmentPlan,
        @Nullable String internalNote,
        List<MedicineItem> prescription,
        List<AddendumResponse> addenda) {

    /** An Addendum with the current username of the Veterinarian who added it. */
    public record AddendumResponse(UUID authorId, String authorUsername, String text, Instant addedAt) {}

    static MedicalRecordResponse of(NamedVisit named) {
        var medicalRecord = named.visit().medicalRecord();
        return new MedicalRecordResponse(
                medicalRecord.symptoms(),
                medicalRecord.diagnosis(),
                medicalRecord.treatmentPlan(),
                medicalRecord.internalNote(),
                named.prescription().stream().map(MedicineItem::of).toList(),
                named.visit().addenda().stream()
                        .map(addendum -> new AddendumResponse(
                                addendum.authorId(),
                                named.usernameOf(addendum.authorId()),
                                addendum.text(),
                                addendum.addedAt()))
                        .toList());
    }
}
