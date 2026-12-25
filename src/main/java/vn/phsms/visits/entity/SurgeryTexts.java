package vn.phsms.visits.entity;

import org.jspecify.annotations.Nullable;
import vn.phsms.shared.OptionalText;

/**
 * What a Veterinarian writes about a finished Surgery: the anesthetic, what was done, and the aftercare for the
 * Customer to follow at home. The anesthetic and the aftercare are null when they are left out or blank. Customers see
 * only the aftercare. None of them is ever logged.
 */
public record SurgeryTexts(
        @Nullable String anesthetic,
        String description,
        @Nullable String aftercare) {

    public SurgeryTexts {
        anesthetic = OptionalText.strippedOrNull(anesthetic);
        description = description.strip();
        aftercare = OptionalText.strippedOrNull(aftercare);
    }
}
