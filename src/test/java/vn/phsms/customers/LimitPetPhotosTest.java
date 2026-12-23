package vn.phsms.customers;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.PetPhotosApi.photoOf;
import static vn.phsms.customers.PetPhotosApi.requestAttachPhoto;
import static vn.phsms.customers.PetPhotosApi.requestPhotoUpload;
import static vn.phsms.customers.PetPhotosApi.sendToStorage;
import static vn.phsms.customers.PetPhotosApi.startPhotoUpload;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.versionOf;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.phsms.support.ApiTest;

class LimitPetPhotosTest extends ApiTest {

    private static final long TEN_MEGABYTES = 10_000_000;

    @ParameterizedTest
    @ValueSource(strings = {"image/jpeg", "image/png", "image/webp"})
    void photo_of_up_to_10_megabytes_is_accepted(String contentType) {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Gạo"));

        // when
        var response = requestPhotoUpload(customer, petId, contentType, TEN_MEGABYTES);

        // then
        response.expectStatus().isOk();
    }

    @ParameterizedTest
    @ValueSource(strings = {"application/pdf", "text/html", "video/mp4", "image/svg+xml", "image/*"})
    void other_content_type_is_refused_with_photo_type_not_supported(String contentType) {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Đậu"));

        // when
        var response = requestPhotoUpload(customer, petId, contentType, 1000);

        // then
        expectRefused(response, 400, "photo-type-not-supported");
    }

    @ParameterizedTest
    @ValueSource(longs = {TEN_MEGABYTES + 1, 0, -1})
    void photo_that_is_too_large_or_empty_is_refused(long sizeBytes) {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Voi"));

        // when
        var response = requestPhotoUpload(customer, petId, "image/jpeg", sizeBytes);

        // then
        response.expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("validation-failed")
                .jsonPath("$.errors[0].field")
                .isEqualTo("sizeBytes");
    }

    @Test
    void storage_refuses_a_file_of_another_size_or_type_than_the_upload_was_started_with() throws Exception {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Chuột"));
        var photo = photoOf("Chuột");
        var upload = startPhotoUpload(customer, petId, "image/jpeg", photo.length);

        // when
        var larger = sendToStorage(upload.uploadUrl(), "image/jpeg", new byte[photo.length + 1]);
        var ofAnotherType = sendToStorage(upload.uploadUrl(), "text/html", photo);

        // then
        assertThat(larger.statusCode()).isEqualTo(403);
        assertThat(ofAnotherType.statusCode()).isEqualTo(403);
        expectRefused(
                requestAttachPhoto(customer, petId, upload.photoId(), versionOf(customer, petId)),
                409,
                "photo-not-uploaded");
    }
}
