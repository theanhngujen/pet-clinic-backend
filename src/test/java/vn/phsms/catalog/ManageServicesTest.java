package vn.phsms.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static vn.phsms.catalog.CatalogApi.DEACTIVATE_SERVICE;
import static vn.phsms.catalog.CatalogApi.SERVICE;
import static vn.phsms.catalog.CatalogApi.SERVICES;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.fixedPriceService;
import static vn.phsms.catalog.CatalogApi.requestCreateService;
import static vn.phsms.catalog.CatalogApi.requestDeactivate;
import static vn.phsms.catalog.CatalogApi.requestDeactivateServiceCategory;
import static vn.phsms.catalog.CatalogApi.requestEdit;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.catalog.CatalogApi.weightTier;
import static vn.phsms.catalog.CatalogApi.weightTierFrom;
import static vn.phsms.catalog.CatalogApi.weightTieredService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.ParameterizedTypeReference;
import vn.phsms.catalog.CatalogApi.Created;
import vn.phsms.support.ApiTest;

class ManageServicesTest extends ApiTest {

    @Test
    void admin_creates_a_service_with_a_fixed_price_and_reads_it_back() {
        // given
        var admin = asFirstAdmin();
        var serviceCategoryId = createUniqueServiceCategory();
        var name = uniqueServiceName();

        // when
        var created = requestCreateService(admin, fixedPriceService(serviceCategoryId, name, 150_000));

        // then
        var location = created.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.id")
                .isNotEmpty()
                .returnResult()
                .getResponseHeaders()
                .getLocation();
        assertThat(location).isNotNull();
        admin.get()
                .uri(location)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.serviceCategoryId")
                .isEqualTo(serviceCategoryId.toString())
                .jsonPath("$.name")
                .isEqualTo(name)
                .jsonPath("$.price")
                .isEqualTo(150_000)
                .jsonPath("$.weightTiers")
                .isEmpty()
                .jsonPath("$.active")
                .isEqualTo(true);
    }

    static Stream<Arguments> pricesThatAreNotExactlyOne() {
        return Stream.of(
                arguments(named("neither a price nor Weight Tiers", Map.of())),
                arguments(named(
                        "both a price and Weight Tiers",
                        Map.of("price", 150_000, "weightTiers", List.of(weightTierFrom("0", 150_000))))));
    }

    @ParameterizedTest
    @MethodSource("pricesThatAreNotExactlyOne")
    void service_needs_either_a_fixed_price_or_weight_tiers(Map<String, Object> pricing) {
        // given
        var admin = asFirstAdmin();
        var service = new HashMap<>(pricing);
        service.put("serviceCategoryId", createUniqueServiceCategory());
        service.put("name", uniqueServiceName());

        // when
        var response = requestCreateService(admin, service);

        // then
        response.expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("price-or-weight-tiers-required");
    }

    @Test
    void service_in_an_unknown_service_category_is_refused() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = requestCreateService(admin, fixedPriceService(UUID.randomUUID(), uniqueServiceName(), 1));

        // then
        response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("service-category-not-found");
    }

    @Test
    void service_in_a_deactivated_service_category_is_refused() {
        // given
        var admin = asFirstAdmin();
        var serviceCategoryId = createUniqueServiceCategory();
        requestDeactivateServiceCategory(admin, serviceCategoryId)
                .expectStatus()
                .isOk();

        // when
        var response = requestCreateService(admin, fixedPriceService(serviceCategoryId, uniqueServiceName(), 1));

        // then
        response.expectStatus()
                .isEqualTo(409)
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("service-category-deactivated");
    }

    @ParameterizedTest
    @ValueSource(longs = {-1, 1_000_000_001})
    void service_whose_price_is_negative_or_above_a_billion_dong_is_refused(long price) {
        // given
        var admin = asFirstAdmin();

        // when
        var response = requestCreateService(
                admin, fixedPriceService(createUniqueServiceCategory(), uniqueServiceName(), price));

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("validation-failed");
    }

    @Test
    void admin_edits_a_service_into_another_service_category_priced_by_weight_tiers() {
        // given
        var admin = asFirstAdmin();
        var service = createService(admin, fixedPriceService(createUniqueServiceCategory(), uniqueServiceName(), 1));
        var grooming = weightTieredService(
                createUniqueServiceCategory(),
                uniqueServiceName(),
                List.of(weightTier("0", "5", 150_000), weightTierFrom("5", 200_000)));

        // when
        var response = requestEdit(admin, SERVICE, service.id(), grooming, service.version());

        // then
        response.expectStatus().isOk();
        admin.get()
                .uri(SERVICE, service.id())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.serviceCategoryId")
                .isEqualTo(grooming.get("serviceCategoryId").toString())
                .jsonPath("$.name")
                .isEqualTo(grooming.get("name"))
                .jsonPath("$.price")
                .isEmpty()
                .jsonPath("$.weightTiers[*].price")
                .isEqualTo(List.of(150_000, 200_000));
    }

    @Test
    void editing_a_service_based_on_an_outdated_version_is_refused_as_concurrent_modification() {
        // given
        var admin = asFirstAdmin();
        var serviceCategoryId = createUniqueServiceCategory();
        var service = createService(admin, fixedPriceService(serviceCategoryId, uniqueServiceName(), 1));
        requestEdit(
                        admin,
                        SERVICE,
                        service.id(),
                        fixedPriceService(serviceCategoryId, uniqueServiceName(), 2),
                        service.version())
                .expectStatus()
                .isOk();

        // when
        var response = requestEdit(
                admin,
                SERVICE,
                service.id(),
                fixedPriceService(serviceCategoryId, uniqueServiceName(), 3),
                service.version());

        // then
        response.expectStatus().isEqualTo(409).expectBody().jsonPath("$.code").isEqualTo("concurrent-modification");
    }

    @Test
    void editing_an_unknown_service_answers_service_not_found() {
        // given
        var admin = asFirstAdmin();
        var edit = fixedPriceService(createUniqueServiceCategory(), uniqueServiceName(), 1);

        // when
        var response = requestEdit(admin, SERVICE, UUID.randomUUID(), edit, 0);

        // then
        response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("service-not-found");
    }

    @Test
    void moving_a_service_into_a_deactivated_service_category_is_refused() {
        // given
        var admin = asFirstAdmin();
        var service = createService(admin, fixedPriceService(createUniqueServiceCategory(), uniqueServiceName(), 1));
        var deactivatedCategoryId = createUniqueServiceCategory();
        requestDeactivateServiceCategory(admin, deactivatedCategoryId)
                .expectStatus()
                .isOk();
        var edit = fixedPriceService(deactivatedCategoryId, uniqueServiceName(), 1);

        // when
        var response = requestEdit(admin, SERVICE, service.id(), edit, service.version());

        // then
        response.expectStatus()
                .isEqualTo(409)
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("service-category-deactivated");
    }

    @Test
    void admin_lists_services_by_name_including_the_ones_they_created() {
        // given
        var admin = asFirstAdmin();
        var serviceCategoryId = createUniqueServiceCategory();
        var suffix = uniqueServiceName();
        var second = createService(admin, fixedPriceService(serviceCategoryId, "B " + suffix, 1));
        var first = createService(admin, fixedPriceService(serviceCategoryId, "A " + suffix, 1));

        // when
        var response = admin.get().uri(SERVICES).exchange();

        // then
        var listed = response.expectStatus()
                .isOk()
                .returnResult(new ParameterizedTypeReference<List<Created>>() {})
                .getResponseBody();
        assertThat(listed).extracting(Created::id).containsSubsequence(first.id(), second.id());
    }

    @Test
    void deactivated_service_stays_readable_and_listed_but_is_flagged_inactive() {
        // given
        var admin = asFirstAdmin();
        var service = createService(admin, fixedPriceService(createUniqueServiceCategory(), uniqueServiceName(), 1));

        // when
        var response = requestDeactivate(admin, DEACTIVATE_SERVICE, service.id());

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.active").isEqualTo(false);
        admin.get()
                .uri(SERVICE, service.id())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.active")
                .isEqualTo(false);
        admin.get()
                .uri(SERVICES)
                .exchange()
                .expectBody()
                .jsonPath("$[?(@.id == '" + service.id() + "')].active")
                .isEqualTo(List.of(false));
    }
}
