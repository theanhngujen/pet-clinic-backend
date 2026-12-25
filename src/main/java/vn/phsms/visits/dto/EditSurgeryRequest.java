package vn.phsms.visits.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;
import vn.phsms.visits.entity.SurgeryTexts;

/**
 * The texts of a finished Surgery, which replace those written before, and the {@code version} of the Surgery the
 * client last read. An anesthetic or aftercare that is left out, null or blank is removed.
 */
public record EditSurgeryRequest(
        @Size(max = 4000) @Nullable String anesthetic,
        @NotBlank @Size(max = 4000) String description,
        @Size(max = 4000) @Nullable String aftercare,
        @NotNull Long version) {

    public SurgeryTexts texts() {
        return new SurgeryTexts(anesthetic, description, aftercare);
    }
}
