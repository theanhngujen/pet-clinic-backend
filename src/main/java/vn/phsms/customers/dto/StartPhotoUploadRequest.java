package vn.phsms.customers.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import vn.phsms.customers.photo.PhotoType;

/**
 * The photo a client is about to upload for a Pet: its content type, {@code image/jpeg}, {@code image/png} or
 * {@code image/webp}, and its exact size, at most 10 MB. Another content type is refused with photo-type-not-supported.
 */
public record StartPhotoUploadRequest(
        @NotBlank @Size(max = 100) String contentType,
        @NotNull @Positive @Max(MAX_SIZE_BYTES) Long sizeBytes) {

    private static final long MAX_SIZE_BYTES = 10_000_000;

    /** The type of the photo; fails with photo-type-not-supported for one that is not accepted. */
    public PhotoType type() {
        return PhotoType.parse(contentType);
    }
}
