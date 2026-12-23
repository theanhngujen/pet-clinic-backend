package vn.phsms.customers;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.PetPhotosApi.requestAttachPhoto;
import static vn.phsms.customers.PetPhotosApi.startPhotoUpload;
import static vn.phsms.customers.PetsApi.versionOf;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import vn.phsms.support.ApiTest;

class ReachPhotoStorageTest extends ApiTest {

    private static final String NOTHING_LISTENS_HERE = "http://localhost:1";

    @Test
    void attaching_a_photo_while_the_storage_is_down_is_refused_with_photo_storage_unavailable() {
        // given
        var staffMember = createStaffMember("CUSTOMER_SERVICE_STAFF");
        var customerServiceStaff = signedIn(signIn(staffMember.username(), staffMember.password()));
        var petId = addPetOfNewCustomer(customerServiceStaff);
        var version = versionOf(customerServiceStaff, petId);

        // when
        try (var instance = startAnotherInstance(Map.of("PHSMS_STORAGE_ENDPOINT", NOTHING_LISTENS_HERE))) {
            var response = requestAttachPhoto(signedInTo(instance, staffMember), petId, UUID.randomUUID(), version);

            // then
            expectRefused(response, 503, "photo-storage-unavailable");
        }
    }

    @Test
    void upload_url_leads_to_the_address_at_which_clients_reach_the_storage() {
        // given
        var staffMember = createStaffMember("CUSTOMER_SERVICE_STAFF");
        var petId = addPetOfNewCustomer(signedIn(signIn(staffMember.username(), staffMember.password())));

        // when
        try (var instance =
                startAnotherInstance(Map.of("PHSMS_STORAGE_PUBLIC_ENDPOINT", "https://photos.example.com"))) {
            var upload = startPhotoUpload(signedInTo(instance, staffMember), petId, "image/jpeg", 1000);

            // then
            assertThat(upload.uploadUrl()).hasScheme("https").hasHost("photos.example.com");
        }
    }
}
