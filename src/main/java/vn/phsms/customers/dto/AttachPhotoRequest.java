package vn.phsms.customers.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * The uploaded photo to show for a Pet, in place of the one it has, with the {@code version} of the Pet last read: an
 * older version is refused with concurrent-modification.
 */
public record AttachPhotoRequest(
        @NotNull UUID photoId, @NotNull Long version) {}
