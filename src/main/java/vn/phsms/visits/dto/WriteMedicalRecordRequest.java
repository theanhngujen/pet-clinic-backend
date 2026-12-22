package vn.phsms.visits.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;
import vn.phsms.visits.entity.MedicalRecord;

/**
 * The whole Medical Record of a Visit, which replaces what was written before, and the {@code version} of the Visit the
 * client last read. A part left out, null or blank is not written yet.
 */
public record WriteMedicalRecordRequest(
        @Size(max = 4000) @Nullable String symptoms,
        @Size(max = 4000) @Nullable String diagnosis,
        @Size(max = 4000) @Nullable String treatmentPlan,
        @Size(max = 4000) @Nullable String internalNote,
        @NotNull Long version) {

    public MedicalRecord medicalRecord() {
        return new MedicalRecord(
                writtenOrNull(symptoms),
                writtenOrNull(diagnosis),
                writtenOrNull(treatmentPlan),
                writtenOrNull(internalNote));
    }

    private static @Nullable String writtenOrNull(@Nullable String part) {
        return part == null || part.isBlank() ? null : part;
    }
}
