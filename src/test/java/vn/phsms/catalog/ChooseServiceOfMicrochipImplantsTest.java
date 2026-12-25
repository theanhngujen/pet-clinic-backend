package vn.phsms.catalog;

import static vn.phsms.catalog.CatalogApi.DEACTIVATE_SERVICE;
import static vn.phsms.catalog.CatalogApi.chooseServiceOfMicrochipImplants;
import static vn.phsms.catalog.CatalogApi.requestChooseServiceOfMicrochipImplants;
import static vn.phsms.catalog.CatalogApi.requestDeactivate;
import static vn.phsms.catalog.CatalogApi.requestServiceOfMicrochipImplants;
import static vn.phsms.catalog.CatalogApi.versionOfMicrochipImplantBilling;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** The choice is one for the whole chain, so what a test finds chosen is whatever another test chose before. */
class ChooseServiceOfMicrochipImplantsTest extends ApiTest {

    private RestTestClient admin;
    private UUID serviceId;

    @BeforeEach
    void createServiceToBillImplantsAs() {
        admin = asFirstAdmin();
        serviceId = createUniqueService(350_000);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void admin_chooses_the_service_that_implants_are_billed_as_and_staff_of_any_clinic_read_it(String readerRole) {
        // given
        var version = versionOfMicrochipImplantBilling(admin);

        // when
        var response = requestChooseServiceOfMicrochipImplants(admin, serviceId, version);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.serviceId")
                .isEqualTo(serviceId.toString())
                .jsonPath("$.version")
                .isEqualTo(version + 1);
        requestServiceOfMicrochipImplants(signedInAs(readerRole))
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.serviceId")
                .isEqualTo(serviceId.toString());
    }

    @Test
    void unknown_or_deactivated_service_is_not_chosen() {
        // given
        chooseServiceOfMicrochipImplants(admin, serviceId);
        var version = versionOfMicrochipImplantBilling(admin);
        var deactivated = createUniqueService(350_000);
        requestDeactivate(admin, DEACTIVATE_SERVICE, deactivated).expectStatus().isOk();

        // when
        var ofUnknown = requestChooseServiceOfMicrochipImplants(admin, UUID.randomUUID(), version);
        var ofDeactivated = requestChooseServiceOfMicrochipImplants(admin, deactivated, version);

        // then
        expectRefused(ofUnknown, 404, "service-not-found");
        expectRefused(ofDeactivated, 409, "service-deactivated");
        expectChosen(serviceId);
    }

    @Test
    void choice_based_on_an_outdated_version_is_refused_with_concurrent_modification() {
        // given
        var readVersion = versionOfMicrochipImplantBilling(admin);
        chooseServiceOfMicrochipImplants(admin, serviceId);

        // when
        var response = requestChooseServiceOfMicrochipImplants(admin, createUniqueService(350_000), readVersion);

        // then
        expectRefused(response, 409, "concurrent-modification");
        expectChosen(serviceId);
    }

    @Test
    void admin_takes_the_choice_back() {
        // given
        chooseServiceOfMicrochipImplants(admin, serviceId);

        // when
        var response = requestChooseServiceOfMicrochipImplants(admin, null, versionOfMicrochipImplantBilling(admin));

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.serviceId").isEmpty();
        requestServiceOfMicrochipImplants(admin)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.serviceId")
                .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF", "CUSTOMER"})
    void only_an_admin_chooses(String role) {
        // given
        chooseServiceOfMicrochipImplants(admin, serviceId);
        var version = versionOfMicrochipImplantBilling(admin);

        // when
        var response = requestChooseServiceOfMicrochipImplants(signedInAs(role), null, version);

        // then
        expectForbidden(response);
        expectChosen(serviceId);
    }

    @Test
    void customer_does_not_read_the_choice() {
        // given
        var customer = signedInAs("CUSTOMER");

        // when
        var response = requestServiceOfMicrochipImplants(customer);

        // then
        expectForbidden(response);
    }

    private void expectChosen(UUID expectedServiceId) {
        requestServiceOfMicrochipImplants(admin)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.serviceId")
                .isEqualTo(expectedServiceId.toString());
    }
}
