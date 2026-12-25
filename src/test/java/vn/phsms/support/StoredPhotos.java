package vn.phsms.support;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/** Sends photos to object storage and reads them there as a client does, whichever record they are of. */
public final class StoredPhotos {

    private StoredPhotos() {}

    /**
     * Uploads the bytes as the JPEG photo this upload was started for and returns the photo's id, failing the test if
     * either was refused.
     */
    public static UUID uploadTo(ResponseSpec started, byte[] photo) throws IOException, InterruptedException {
        var upload =
                started.expectStatus().isOk().returnResult(StartedUpload.class).getResponseBody();
        var response = sendToStorage(upload.uploadUrl(), "image/jpeg", photo);
        if (response.statusCode() != 200) {
            throw new AssertionError("The storage refused the photo: " + response.statusCode());
        }
        return upload.photoId();
    }

    /** Uploads the bytes to object storage as a client does, without an access token. */
    public static HttpResponse<byte[]> sendToStorage(URI uploadUrl, String contentType, byte[] bytes)
            throws IOException, InterruptedException {
        return exchange(HttpRequest.newBuilder(uploadUrl)
                .header("Content-Type", contentType)
                .PUT(BodyPublishers.ofByteArray(bytes))
                .build());
    }

    /** Reads a photo from object storage as a client does, without an access token. */
    public static HttpResponse<byte[]> readFromStorage(URI photoUrl) throws IOException, InterruptedException {
        return exchange(HttpRequest.newBuilder(photoUrl).build());
    }

    private static HttpResponse<byte[]> exchange(HttpRequest request) throws IOException, InterruptedException {
        try (var http = HttpClient.newHttpClient()) {
            return http.send(request, BodyHandlers.ofByteArray());
        }
    }

    /** Different bytes for each photo; the storage and the API never look into them. */
    public static byte[] photoOf(String name) {
        return ("a photo of " + name).getBytes(StandardCharsets.UTF_8);
    }

    /** What a client gets to upload a photo with. */
    public record StartedUpload(UUID photoId, URI uploadUrl) {}
}
