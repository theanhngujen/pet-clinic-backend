package vn.phsms.customers;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.PetPhotosApi.givePhoto;
import static vn.phsms.customers.PetPhotosApi.photoOf;
import static vn.phsms.customers.PetPhotosApi.photoUrlOf;
import static vn.phsms.customers.PetPhotosApi.readFromStorage;
import static vn.phsms.customers.PetPhotosApi.requestAttachPhoto;
import static vn.phsms.customers.PetPhotosApi.requestPhotoUpload;
import static vn.phsms.customers.PetPhotosApi.uploadPhoto;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.versionOf;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.util.UriComponentsBuilder;
import vn.phsms.support.ApiTest;

class KeepPetPhotosPrivateTest extends ApiTest {

    @Test
    void customer_cannot_upload_or_attach_a_photo_for_the_pet_of_another_customer() throws Exception {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Đốm"));
        var photoId = uploadPhoto(customer, petId, photoOf("Đốm"));
        var anotherCustomer = signedIn(signInCustomer(uniquePhoneNumber()));

        // when
        var upload = requestPhotoUpload(anotherCustomer, petId, "image/jpeg", 1000);
        var attached = requestAttachPhoto(anotherCustomer, petId, photoId, versionOf(customer, petId));

        // then
        expectRefused(upload, 404, "pet-not-found");
        expectRefused(attached, 404, "pet-not-found");
        assertThat(photoUrlOf(customer, petId)).isNull();
    }

    @Test
    void customer_cannot_attach_the_photo_of_another_customers_pet_to_their_own() throws Exception {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var photoId = uploadPhoto(customer, addOwnPet(customer, dog("Mít")), photoOf("Mít"));
        var anotherCustomer = signedIn(signInCustomer(uniquePhoneNumber()));
        var otherPetId = addOwnPet(anotherCustomer, dog("Xoài"));

        // when
        var response = requestAttachPhoto(anotherCustomer, otherPetId, photoId, versionOf(anotherCustomer, otherPetId));

        // then
        expectRefused(response, 409, "photo-not-uploaded");
    }

    @Test
    void photo_cannot_be_read_without_its_signed_url() throws Exception {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Bắp"));
        givePhoto(customer, petId, photoOf("Bắp"));

        // when
        var unsigned = UriComponentsBuilder.fromUri(photoUrlOf(customer, petId))
                .replaceQuery(null)
                .build()
                .toUri();

        // then
        assertThat(readFromStorage(unsigned).statusCode()).isEqualTo(403);
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "ADMIN"})
    void neither_veterinarians_nor_admins_give_a_pet_a_photo(String role) {
        // given
        var other = signedInAs(role);
        var petId = addPetOfNewCustomer(asNewStaffMember("CUSTOMER_SERVICE_STAFF"));

        // when
        var upload = requestPhotoUpload(other, petId, "image/jpeg", 1000);
        var attached = requestAttachPhoto(other, petId, UUID.randomUUID(), 0);

        // then
        expectForbidden(upload);
        expectForbidden(attached);
    }
}
