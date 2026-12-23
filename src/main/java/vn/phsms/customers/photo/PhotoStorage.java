package vn.phsms.customers.photo;

import java.net.URI;
import java.time.Duration;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import vn.phsms.shared.DomainException;
import vn.phsms.shared.ExternalCall;

/**
 * Photos in object storage. Clients send and read the bytes themselves through signed URLs, which hold on the real
 * clock because the storage checks them on its own.
 */
@Component
public class PhotoStorage {

    /** Long enough to send a photo over a slow mobile connection. */
    private static final Duration UPLOAD_URL_LIFETIME = Duration.ofMinutes(10);
    /** As long as an access token. */
    private static final Duration READ_URL_LIFETIME = Duration.ofMinutes(15);

    private final S3Client storage;
    private final S3Presigner signer;
    private final String bucket;

    PhotoStorage(S3Client storage, S3Presigner signer, PhotoStorageSettings settings) {
        this.storage = storage;
        this.signer = signer;
        this.bucket = settings.bucket();
    }

    /**
     * A URL to upload the photo with this key to. The type and size are signed, so the storage refuses a photo of
     * another type or size.
     */
    public URI uploadUrl(String key, PhotoType type, long sizeBytes) {
        var signed = signer.presignPutObject(request -> request.signatureDuration(UPLOAD_URL_LIFETIME)
                .putObjectRequest(photo -> photo.bucket(bucket)
                        .key(key)
                        .contentType(type.contentType())
                        .contentLength(sizeBytes)));
        return URI.create(signed.url().toString());
    }

    /** A URL to read the photo with this key from. */
    public URI readUrl(String key) {
        var signed = signer.presignGetObject(request -> request.signatureDuration(READ_URL_LIFETIME)
                .getObjectRequest(photo -> photo.bucket(bucket).key(key)));
        return URI.create(signed.url().toString());
    }

    /**
     * Whether the photo with this key was uploaded. Asks the storage, so call it with no transaction open; fails with
     * photo-storage-unavailable when it does not answer.
     */
    public boolean contains(String key) {
        ExternalCall.refuseInsideTransaction();
        try {
            storage.headObject(photo -> photo.bucket(bucket).key(key));
            return true;
        } catch (NoSuchKeyException _) {
            return false;
        } catch (SdkException e) {
            throw new DomainException(
                    "photo-storage-unavailable",
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Photos cannot be stored right now; try again later",
                    e);
        }
    }
}
