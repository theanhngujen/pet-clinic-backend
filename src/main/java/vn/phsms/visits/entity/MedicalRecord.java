package vn.phsms.visits.entity;

import org.jspecify.annotations.Nullable;
import vn.phsms.shared.OptionalText;

/**
 * What a Veterinarian writes in the Medical Record of a Visit, besides the weight. Each part is null until it is
 * written; a blank part is not. Customers never see the Internal Note.
 */
public record MedicalRecord(
        @Nullable String symptoms,
        @Nullable String diagnosis,
        @Nullable String treatmentPlan,
        @Nullable String internalNote) {

    public MedicalRecord {
        symptoms = OptionalText.strippedOrNull(symptoms);
        diagnosis = OptionalText.strippedOrNull(diagnosis);
        treatmentPlan = OptionalText.strippedOrNull(treatmentPlan);
        internalNote = OptionalText.strippedOrNull(internalNote);
    }
}
