package vn.phsms.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.catalog.CatalogApi.SERVICE_CATEGORIES;
import static vn.phsms.catalog.CatalogApi.SERVICE_CATEGORY;
import static vn.phsms.catalog.CatalogApi.createServiceCategory;
import static vn.phsms.catalog.CatalogApi.requestCreateServiceCategory;
import static vn.phsms.catalog.CatalogApi.requestDeactivateServiceCategory;
import static vn.phsms.catalog.CatalogApi.requestRenameServiceCategory;
import static vn.phsms.catalog.CatalogApi.uniqueServiceCategoryName;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import vn.phsms.catalog.CatalogApi.CreatedServiceCategory;
import vn.phsms.support.ApiTest;

class ManageServiceCategoriesTest extends ApiTest {

    @Test
    void admin_creates_a_service_category_and_reads_it_back() {
        // given
        var admin = asFirstAdmin();
        var name = uniqueServiceCategoryName();

        // when
        var created = requestCreateServiceCategory(admin, name);

        // then
        var location = created.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.id")
                .isNotEmpty()
                .jsonPath("$.name")
                .isEqualTo(name)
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
                .jsonPath("$.name")
                .isEqualTo(name)
                .jsonPath("$.active")
                .isEqualTo(true);
    }

    @Test
    void admin_lists_service_categories_by_name_including_the_ones_they_created() {
        // given
        var admin = asFirstAdmin();
        var suffix = uniqueServiceCategoryName();
        var second = createServiceCategory(admin, "B " + suffix);
        var first = createServiceCategory(admin, "A " + suffix);

        // when
        var response = admin.get().uri(SERVICE_CATEGORIES).exchange();

        // then
        var listed = response.expectStatus()
                .isOk()
                .returnResult(new ParameterizedTypeReference<List<CreatedServiceCategory>>() {})
                .getResponseBody();
        assertThat(listed).extracting(CreatedServiceCategory::id).containsSubsequence(first.id(), second.id());
    }

    @Test
    void admin_renames_a_service_category() {
        // given
        var admin = asFirstAdmin();
        var category = createServiceCategory(admin, uniqueServiceCategoryName());
        var newName = uniqueServiceCategoryName();

        // when
        var response = requestRenameServiceCategory(admin, category.id(), newName, category.version());

        // then
        response.expectStatus().isOk();
        admin.get()
                .uri(SERVICE_CATEGORY, category.id())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo(newName);
    }

    @Test
    void renaming_based_on_an_outdated_version_is_refused_as_concurrent_modification() {
        // given
        var admin = asFirstAdmin();
        var category = createServiceCategory(admin, uniqueServiceCategoryName());
        requestRenameServiceCategory(admin, category.id(), uniqueServiceCategoryName(), category.version())
                .expectStatus()
                .isOk();

        // when
        var response =
                requestRenameServiceCategory(admin, category.id(), uniqueServiceCategoryName(), category.version());

        // then
        response.expectStatus().isEqualTo(409).expectBody().jsonPath("$.code").isEqualTo("concurrent-modification");
    }

    @Test
    void renaming_an_unknown_service_category_answers_service_category_not_found() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = requestRenameServiceCategory(admin, UUID.randomUUID(), uniqueServiceCategoryName(), 0);

        // then
        response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("service-category-not-found");
    }

    @Test
    void service_category_without_a_name_is_refused() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = requestCreateServiceCategory(admin, " ");

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("validation-failed");
    }

    @Test
    void deactivated_service_category_stays_readable_but_is_flagged_inactive() {
        // given
        var admin = asFirstAdmin();
        var category = createServiceCategory(admin, uniqueServiceCategoryName());

        // when
        var response = requestDeactivateServiceCategory(admin, category.id());

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.active").isEqualTo(false);
        admin.get()
                .uri(SERVICE_CATEGORY, category.id())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.active")
                .isEqualTo(false);
    }

    @Test
    void deactivated_service_category_is_still_listed() {
        // given
        var admin = asFirstAdmin();
        var category = createServiceCategory(admin, uniqueServiceCategoryName());
        requestDeactivateServiceCategory(admin, category.id()).expectStatus().isOk();

        // when
        var response = admin.get().uri(SERVICE_CATEGORIES).exchange();

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[?(@.id == '" + category.id() + "')].active")
                .isEqualTo(List.of(false));
    }
}
