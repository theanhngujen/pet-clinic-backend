package vn.phsms.customers;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.PetPhotosApi.givePhoto;
import static vn.phsms.customers.PetPhotosApi.photoOf;
import static vn.phsms.customers.PetPhotosApi.photoUrlIn;
import static vn.phsms.customers.PetPhotosApi.photoUrlOf;
import static vn.phsms.customers.PetPhotosApi.readFromStorage;
import static vn.phsms.customers.PetPhotosApi.requestAttachPhoto;
import static vn.phsms.customers.PetPhotosApi.requestPhotoUpload;
import static vn.phsms.customers.PetPhotosApi.sendToStorage;
import static vn.phsms.customers.PetPhotosApi.startPhotoUpload;
import static vn.phsms.customers.PetPhotosApi.uploadPhoto;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestEditPet;
import static vn.phsms.customers.PetsApi.requestOwnPets;
import static vn.phsms.customers.PetsApi.requestPetsOfCustomer;
import static vn.phsms.customers.PetsApi.versionOf;

import java.net.URI;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import org.springframework.web.util.UriComponentsBuilder;
import vn.phsms.support.ApiTest;

class GivePetPhotoTest extends ApiTest {

    @Test
    void customer_gives_their_pet_a_photo_and_sees_it() throws Exception {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Vàng"));

        // when
        var upload = startPhotoUpload(customer, petId, "image/png", photoOf("Vàng").length);
        var uploaded = sendToStorage(upload.uploadUrl(), "image/png", photoOf("Vàng"));
        var attached = requestAttachPhoto(customer, petId, upload.photoId(), versionOf(customer, petId));

        // then
        assertThat(uploaded.statusCode()).isEqualTo(200);
        var photo = readFromStorage(photoUrlIn(attached));
        assertThat(photo.statusCode()).isEqualTo(200);
        assertThat(photo.body()).isEqualTo(photoOf("Vàng"));
        assertThat(photo.headers().firstValue("Content-Type")).contains("image/png");
    }

    @Test
    void customer_service_staff_of_any_clinic_give_the_pet_of_a_customer_a_photo() throws Exception {
        // given
        var phoneNumber = uniquePhoneNumber();
        var customerId = createCustomer(asNewStaffMember("CUSTOMER_SERVICE_STAFF"), "Lê Thị Mai", phoneNumber);
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var petId = addPetOfCustomer(customerServiceStaff, customerId, dog("Cún"));

        // when
        givePhoto(customerServiceStaff, petId, photoOf("Cún"));

        // then
        var seenByCustomer = photoUrlOf(signedIn(signInCustomer(phoneNumber)), petId);
        assertThat(readFromStorage(seenByCustomer).body()).isEqualTo(photoOf("Cún"));
    }

    @Test
    void pets_are_listed_with_their_photo_or_none() throws Exception {
        // given
        var phoneNumber = uniquePhoneNumber();
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var customerId = createCustomer(customerServiceStaff, "Bùi Văn Nam", phoneNumber);
        var withPhoto = addPetOfCustomer(customerServiceStaff, customerId, dog("Mực"));
        var withoutPhoto = addPetOfCustomer(customerServiceStaff, customerId, dog("Vện"));
        givePhoto(customerServiceStaff, withPhoto, photoOf("Mực"));

        // when
        var listedForStaff = requestPetsOfCustomer(customerServiceStaff, customerId);
        var listedForCustomer = requestOwnPets(signedIn(signInCustomer(phoneNumber)));

        // then
        for (var listed : new ResponseSpec[] {listedForStaff, listedForCustomer}) {
            listed.expectStatus()
                    .isOk()
                    .expectBody()
                    .jsonPath("$[?(@.id == '%s')].photoUrl".formatted(withPhoto))
                    .value(urls -> assertThat(urls.toString()).contains("http"))
                    .jsonPath("$[?(@.id == '%s' && @.photoUrl == null)]".formatted(withoutPhoto))
                    .isNotEmpty();
        }
    }

    @Test
    void photo_is_read_for_15_minutes_and_uploaded_within_10_minutes_of_getting_the_url() throws Exception {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Sữa"));
        givePhoto(customer, petId, photoOf("Sữa"));

        // when
        var photoUrl = photoUrlOf(customer, petId);
        var uploadUrl = startPhotoUpload(customer, petId, "image/jpeg", 1000).uploadUrl();

        // then
        assertThat(secondsUntilExpiryOf(photoUrl)).isEqualTo("900");
        assertThat(secondsUntilExpiryOf(uploadUrl)).isEqualTo("600");
    }

    private static String secondsUntilExpiryOf(URI signedUrl) {
        return UriComponentsBuilder.fromUri(signedUrl).build().getQueryParams().getFirst("X-Amz-Expires");
    }

    @Test
    void new_photo_takes_the_place_of_the_one_the_pet_has() throws Exception {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Bông"));
        givePhoto(customer, petId, photoOf("Bông as a puppy"));

        // when
        givePhoto(customer, petId, photoOf("Bông today"));

        // then
        assertThat(readFromStorage(photoUrlOf(customer, petId)).body()).isEqualTo(photoOf("Bông today"));
    }

    @Test
    void pet_keeps_its_photo_when_its_details_are_edited() throws Exception {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Tôm"));
        givePhoto(customer, petId, photoOf("Tôm"));

        // when
        var edited = requestEditPet(
                customer, petId, Map.of("name", "Tôm Tôm", "species", "DOG", "version", versionOf(customer, petId)));

        // then
        assertThat(readFromStorage(photoUrlIn(edited)).body()).isEqualTo(photoOf("Tôm"));
    }

    @Test
    void photo_that_was_not_uploaded_is_refused_with_photo_not_uploaded() {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Nâu"));
        var upload = startPhotoUpload(customer, petId, "image/jpeg", 1000);

        // when
        var notYetUploaded = requestAttachPhoto(customer, petId, upload.photoId(), versionOf(customer, petId));
        var unknown = requestAttachPhoto(customer, petId, UUID.randomUUID(), versionOf(customer, petId));

        // then
        expectRefused(notYetUploaded, 409, "photo-not-uploaded");
        expectRefused(unknown, 409, "photo-not-uploaded");
        assertThat(photoUrlOf(customer, petId)).isNull();
    }

    @Test
    void photo_attached_to_an_outdated_version_is_refused_with_concurrent_modification() throws Exception {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Đen"));
        var readVersion = versionOf(customer, petId);
        var photoId = uploadPhoto(customer, petId, photoOf("Đen"));
        requestEditPet(customer, petId, Map.of("name", "Đen Đen", "species", "DOG", "version", readVersion))
                .expectStatus()
                .isOk();

        // when
        var response = requestAttachPhoto(customer, petId, photoId, readVersion);

        // then
        expectRefused(response, 409, "concurrent-modification");
        assertThat(photoUrlOf(customer, petId)).isNull();
    }

    @Test
    void unknown_pet_is_refused_with_pet_not_found() {
        // given
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var response = requestPhotoUpload(customerServiceStaff, UUID.randomUUID(), "image/jpeg", 1000);

        // then
        expectRefused(response, 404, "pet-not-found");
    }
}
