package vn.phsms.customers;

import static vn.phsms.support.StoredPhotos.uploadTo;

import java.io.IOException;
import java.net.URI;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.StoredPhotos.StartedUpload;

/** Requests to the endpoints of the photo of a Pet that several tests share. */
final class PetPhotosApi {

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

    /** The photo of a Pet. */
    private record WithPhoto(URI photoUrl) {}
}
