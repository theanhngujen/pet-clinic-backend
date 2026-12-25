package vn.phsms.visits.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;
import vn.phsms.visits.entity.SurgeryTexts;

/**
 * What a Surgery is finished with: what was done ({@code description}), and optionally the anesthetic and the aftercare
 * for the Customer to follow at home. A blank anesthetic or aftercare counts as left out.
 */
public record FinishSurgeryRequest(
        @Size(max = 4000) @Nullable String anesthetic,
        @NotBlank @Size(max = 4000) String description,
        @Size(max = 4000) @Nullable String aftercare) {

    public SurgeryTexts texts() {
        return new SurgeryTexts(anesthetic, description, aftercare);
    }
}
