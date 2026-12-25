package vn.phsms.customers;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/**
 * Requests about the photo of a Pet that several tests share: to the API, and to object storage as a client does. Tests
 * of the photos of other records send and read theirs the same way.
 */
public final class PetPhotosApi {

    static final String PHOTO_UPLOADS = PetsApi.PET + "/photo-uploads";
    static final String PHOTO = PetsApi.PET + "/photo";

    private PetPhotosApi() {}

    static ResponseSpec requestPhotoUpload(RestTestClient client, UUID petId, String contentType, long sizeBytes) {
        return client.post()
                .uri(PHOTO_UPLOADS, petId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("contentType", contentType, "sizeBytes", sizeBytes))
                .exchange();
    }

    /** Gets an upload URL for a photo of the Pet, failing the test if it is refused. */
    static StartedUpload startPhotoUpload(RestTestClient client, UUID petId, String contentType, long sizeBytes) {
        return requestPhotoUpload(client, petId, contentType, sizeBytes)
                .expectStatus()
                .isOk()
                .returnResult(StartedUpload.class)
                .getResponseBody();
    }

    /** Uploads the bytes as a JPEG photo for the Pet and returns the photo's id, failing the test if it is refused. */
    static UUID uploadPhoto(RestTestClient client, UUID petId, byte[] photo) throws IOException, InterruptedException {
        return uploadTo(requestPhotoUpload(client, petId, "image/jpeg", photo.length), photo);
    }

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

    static ResponseSpec requestAttachPhoto(RestTestClient client, UUID petId, UUID photoId, long version) {
        return client.put()
                .uri(PHOTO, petId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("photoId", photoId, "version", version))
                .exchange();
    }

    /** Uploads the bytes as the Pet's new photo and attaches it, failing the test if either is refused. */
    static void givePhoto(RestTestClient client, UUID petId, byte[] photo) throws IOException, InterruptedException {
        requestAttachPhoto(client, petId, uploadPhoto(client, petId, photo), PetsApi.versionOf(client, petId))
                .expectStatus()
                .isOk();
    }

    /** The URL of the Pet's photo as the client reads it, failing the test if it cannot; null when it has none. */
    static URI photoUrlOf(RestTestClient client, UUID petId) {
        return photoUrlIn(PetsApi.requestPet(client, petId));
    }

    /** The URL of the photo in the response with a Pet, failing the test if the request was refused. */
    static URI photoUrlIn(ResponseSpec pet) {
        return pet.expectStatus()
                .isOk()
                .returnResult(WithPhoto.class)
                .getResponseBody()
                .photoUrl();
    }

    /** Uploads the bytes to object storage as a client does, without an access token. */
    static HttpResponse<byte[]> sendToStorage(URI uploadUrl, String contentType, byte[] bytes)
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

    /** The photo of a Pet. */
    private record WithPhoto(URI photoUrl) {}

    /** What a client gets to upload a photo with. */
    record StartedUpload(UUID photoId, URI uploadUrl) {}
}
