package vn.phsms.catalog;

import static vn.phsms.catalog.CatalogApi.DEACTIVATE_SERVICE;
import static vn.phsms.catalog.CatalogApi.HEALTH_CERTIFICATE_BILLING;
import static vn.phsms.catalog.CatalogApi.MICROCHIP_IMPLANT_BILLING;
import static vn.phsms.catalog.CatalogApi.chooseBilledService;
import static vn.phsms.catalog.CatalogApi.requestBilledService;
import static vn.phsms.catalog.CatalogApi.requestChooseBilledService;
import static vn.phsms.catalog.CatalogApi.requestDeactivate;
import static vn.phsms.catalog.CatalogApi.versionOfBilledService;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.Parameter;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/**
 * Runs for each kind of record that is billed as a Service an Admin chooses. The choice is one for the whole chain, so
 * what a test finds chosen is whatever another test chose before.
 */
@ParameterizedClass
@ValueSource(strings = {MICROCHIP_IMPLANT_BILLING, HEALTH_CERTIFICATE_BILLING})
class ChooseBilledServiceTest extends ApiTest {

    /** The endpoint of the choice for this kind of record. */
    @Parameter
    String billing;

    private RestTestClient admin;
    private UUID serviceId;

    @BeforeEach
    void createServiceToChoose() {
        admin = asFirstAdmin();
        serviceId = createUniqueService(350_000);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void admin_chooses_the_service_that_records_are_billed_as_and_staff_of_any_clinic_read_it(String readerRole) {
        // given
        var version = versionOfBilledService(admin, billing);

        // when
        var response = requestChooseBilledService(admin, billing, serviceId, version);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.serviceId")
                .isEqualTo(serviceId.toString())
                .jsonPath("$.version")
                .isEqualTo(version + 1);
        requestBilledService(signedInAs(readerRole), billing)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.serviceId")
                .isEqualTo(serviceId.toString());
    }

    @Test
    void choice_for_one_kind_of_record_leaves_the_other_as_it_is() {
        // given
        var otherBilling =
                billing.equals(MICROCHIP_IMPLANT_BILLING) ? HEALTH_CERTIFICATE_BILLING : MICROCHIP_IMPLANT_BILLING;
        var otherServiceId = createUniqueService(120_000);
        chooseBilledService(admin, otherBilling, otherServiceId);

        // when
        chooseBilledService(admin, billing, serviceId);

        // then
        expectChosen(billing, serviceId);
        expectChosen(otherBilling, otherServiceId);
    }

    @Test
    void unknown_or_deactivated_service_is_not_chosen() {
        // given
        chooseBilledService(admin, billing, serviceId);
        var version = versionOfBilledService(admin, billing);
        var deactivated = createUniqueService(350_000);
        requestDeactivate(admin, DEACTIVATE_SERVICE, deactivated).expectStatus().isOk();

        // when
        var ofUnknown = requestChooseBilledService(admin, billing, UUID.randomUUID(), version);
        var ofDeactivated = requestChooseBilledService(admin, billing, deactivated, version);

        // then
        expectRefused(ofUnknown, 404, "service-not-found");
        expectRefused(ofDeactivated, 409, "service-deactivated");
        expectChosen(billing, serviceId);
    }

    @Test
    void choice_based_on_an_outdated_version_is_refused_with_concurrent_modification() {
        // given
        var readVersion = versionOfBilledService(admin, billing);
        chooseBilledService(admin, billing, serviceId);

        // when
        var response = requestChooseBilledService(admin, billing, createUniqueService(350_000), readVersion);

        // then
        expectRefused(response, 409, "concurrent-modification");
        expectChosen(billing, serviceId);
    }

    @Test
    void admin_takes_the_choice_back() {
        // given
        chooseBilledService(admin, billing, serviceId);

        // when
        var response = requestChooseBilledService(admin, billing, null, versionOfBilledService(admin, billing));

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.serviceId").isEmpty();
        requestBilledService(admin, billing)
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
        chooseBilledService(admin, billing, serviceId);
        var version = versionOfBilledService(admin, billing);

        // when
        var response = requestChooseBilledService(signedInAs(role), billing, null, version);

        // then
        expectForbidden(response);
        expectChosen(billing, serviceId);
    }

    @Test
    void customer_does_not_read_the_choice() {
        // given
        var customer = signedInAs("CUSTOMER");

        // when
        var response = requestBilledService(customer, billing);

        // then
        expectForbidden(response);
    }

    private void expectChosen(String choice, UUID expectedServiceId) {
        requestBilledService(admin, choice)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.serviceId")
                .isEqualTo(expectedServiceId.toString());
    }
}
