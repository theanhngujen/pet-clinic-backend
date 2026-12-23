package vn.phsms.customers.dto;

import java.net.URI;
import java.util.UUID;
import vn.phsms.customers.service.PhotoUpload;

/**
 * How to upload a photo: within 10 minutes, send its bytes with {@code PUT} to {@code uploadUrl}, with the
 * {@code Content-Type} the upload was started with and without an access token. Then attach {@code photoId} to the Pet.
 */
public record PhotoUploadResponse(UUID photoId, URI uploadUrl) {

    public static PhotoUploadResponse of(PhotoUpload upload) {
        return new PhotoUploadResponse(upload.photoId(), upload.uploadUrl());
    }
}
