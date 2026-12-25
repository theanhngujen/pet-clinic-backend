package vn.phsms.catalog;

import static vn.phsms.catalog.CatalogApi.SERVICE;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.fixedPriceService;
import static vn.phsms.catalog.CatalogApi.requestCreateService;
import static vn.phsms.catalog.CatalogApi.requestEdit;
import static vn.phsms.catalog.CatalogApi.requiringAnesthesia;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

class MarkServicesRequiringAnesthesiaTest extends ApiTest {

    private RestTestClient admin;
    private Map<String, Object> dentalCleaning;

    @BeforeEach
    void describeDentalCleaning() {
        admin = asFirstAdmin();
        dentalCleaning = fixedPriceService(createUniqueServiceCategory(), uniqueServiceName(), 900_000);
    }

    @Test
    void new_service_requires_no_anesthesia_unless_the_admin_says_so() {
        // given
        Map<String, Object> withoutTheMark = Map.of(
                "serviceCategoryId", createUniqueServiceCategory(), "name", uniqueServiceName(), "price", 150_000);

        // when
        var service = createService(admin, withoutTheMark);

        // then
        expectRequiresAnesthesia(admin, service.id(), false);
    }

    @Test
    void admin_creates_a_service_that_requires_anesthesia_and_staff_see_it() {
        // when
        var service = createService(admin, requiringAnesthesia(dentalCleaning));

        // then
        expectRequiresAnesthesia(admin, service.id(), true);
        expectRequiresAnesthesia(asNewStaffMember("CUSTOMER_SERVICE_STAFF"), service.id(), true);
        expectRequiresAnesthesia(asNewStaffMember("VETERINARIAN"), service.id(), true);
    }

    @Test
    void admin_marks_a_service_as_requiring_anesthesia() {
        // given
        var service = createService(admin, dentalCleaning);

        // when
        var response =
                requestEdit(admin, SERVICE, service.id(), requiringAnesthesia(dentalCleaning), service.version());

        // then
        response.expectStatus().isOk();
        expectRequiresAnesthesia(admin, service.id(), true);
    }

    @Test
    void admin_takes_the_mark_off_a_service() {
        // given
        var service = createService(admin, requiringAnesthesia(dentalCleaning));

        // when
        var response = requestEdit(admin, SERVICE, service.id(), dentalCleaning, service.version());

        // then
        response.expectStatus().isOk();
        expectRequiresAnesthesia(admin, service.id(), false);
    }

    @Test
    void edit_that_does_not_say_whether_anesthesia_is_required_is_refused_and_changes_nothing() {
        // given
        var service = createService(admin, requiringAnesthesia(dentalCleaning));
        Map<String, Object> withoutTheMark = Map.of(
                "serviceCategoryId", dentalCleaning.get("serviceCategoryId"), "name", "Renamed", "price", 900_000);

        // when
        var response = requestEdit(admin, SERVICE, service.id(), withoutTheMark, service.version());

        // then
        response.expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("validation-failed")
                .jsonPath("$.errors[0].field")
                .isEqualTo("requiresAnesthesia");
        expectRequiresAnesthesia(admin, service.id(), true);
    }

    @Test
    void staff_do_not_mark_a_service() {
        // given
        var service = createService(admin, dentalCleaning);
        var veterinarian = asNewStaffMember("VETERINARIAN");

        // when
        var creation = requestCreateService(veterinarian, requiringAnesthesia(dentalCleaning));
        var edit = requestEdit(
                veterinarian, SERVICE, service.id(), requiringAnesthesia(dentalCleaning), service.version());

        // then
        expectForbidden(creation);
        expectForbidden(edit);
        expectRequiresAnesthesia(admin, service.id(), false);
    }

    private static void expectRequiresAnesthesia(RestTestClient client, UUID serviceId, boolean requiresAnesthesia) {
        client.get()
                .uri(SERVICE, serviceId)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.requiresAnesthesia")
                .isEqualTo(requiresAnesthesia);
    }
}
