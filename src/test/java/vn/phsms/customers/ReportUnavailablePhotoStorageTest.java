package vn.phsms.customers;

import static vn.phsms.customers.PetPhotosApi.requestAttachPhoto;
import static vn.phsms.customers.PetsApi.versionOf;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.AnotherInstance;
import vn.phsms.support.ApiTest;

class ReportUnavailablePhotoStorageTest extends ApiTest {

    @Test
    void attaching_a_photo_while_the_storage_is_down_is_refused_with_photo_storage_unavailable() {
        // given
        var staffMember = createStaffMember("CUSTOMER_SERVICE_STAFF");
        var customerServiceStaff = signedIn(signIn(staffMember.username(), staffMember.password()));
        var petId = addPetOfNewCustomer(customerServiceStaff);
        var version = versionOf(customerServiceStaff, petId);
        var nothingListensHere = "http://localhost:1";

        // when
        try (var instance = startAnotherInstance(Map.of("PHSMS_STORAGE_ENDPOINT", nothingListensHere))) {
            var response = requestAttachPhoto(signedInTo(instance, staffMember), petId, UUID.randomUUID(), version);

            // then
            expectRefused(response, 503, "photo-storage-unavailable");
        }
    }

    /** The other instance runs on the real clock, on which an access token of the first one has expired. */
    private static RestTestClient signedInTo(AnotherInstance instance, NewStaffMember staffMember) {
        var accessToken = requestSignIn(instance.api(), staffMember.username(), staffMember.password())
                .expectStatus()
                .isOk()
                .returnResult(SignedIn.class)
                .getResponseBody()
                .accessToken();
        return instance.api()
                .mutate()
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .build();
    }

    /** The access token of a sign-in response. */
    private record SignedIn(String accessToken) {}
}
