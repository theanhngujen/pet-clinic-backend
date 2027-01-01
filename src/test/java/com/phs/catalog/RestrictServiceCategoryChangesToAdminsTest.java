package com.phs.catalog;

import static com.phs.catalog.CatalogApi.SERVICE_CATEGORIES;
import static com.phs.catalog.CatalogApi.SERVICE_CATEGORY;
import static com.phs.catalog.CatalogApi.createServiceCategory;
import static com.phs.catalog.CatalogApi.requestCreateServiceCategory;
import static com.phs.catalog.CatalogApi.requestDeactivateServiceCategory;
import static com.phs.catalog.CatalogApi.requestRenameServiceCategory;
import static com.phs.catalog.CatalogApi.uniqueServiceCategoryName;
import static org.assertj.core.api.Assertions.assertThat;

import com.phs.catalog.CatalogApi.CreatedServiceCategory;
import com.phs.support.ApiTest;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.ParameterizedTypeReference;

class RestrictServiceCategoryChangesToAdminsTest extends ApiTest {

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF", "CUSTOMER"})
    void non_admin_is_forbidden_to_create_a_service_category(String role) {
        // given
        var nonAdmin = signedInAs(role);

        // when
        var response = requestCreateServiceCategory(nonAdmin, uniqueServiceCategoryName());

        // then
        expectForbidden(response);
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF", "CUSTOMER"})
    void non_admin_is_forbidden_to_rename_or_deactivate_a_service_category_which_stays_unchanged(String role) {
        // given
        var admin = asFirstAdmin();
        var name = uniqueServiceCategoryName();
        var category = createServiceCategory(admin, name);
        var nonAdmin = signedInAs(role);

        // when
        var renamed =
                requestRenameServiceCategory(nonAdmin, category.id(), uniqueServiceCategoryName(), category.version());
        var deactivated = requestDeactivateServiceCategory(nonAdmin, category.id());

        // then
        expectForbidden(renamed);
        expectForbidden(deactivated);
        admin.get()
                .uri(SERVICE_CATEGORY, category.id())
                .exchange()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo(name)
                .jsonPath("$.active")
                .isEqualTo(true);
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF", "CUSTOMER"})
    void every_signed_in_person_can_read_service_categories(String role) {
        // given
        var category = createServiceCategory(asFirstAdmin(), uniqueServiceCategoryName());
        var nonAdmin = signedInAs(role);

        // when
        var list = nonAdmin.get().uri(SERVICE_CATEGORIES).exchange();
        var single = nonAdmin.get().uri(SERVICE_CATEGORY, category.id()).exchange();

        // then
        var listed = list.expectStatus()
                .isOk()
                .returnResult(new ParameterizedTypeReference<List<CreatedServiceCategory>>() {})
                .getResponseBody();
        assertThat(listed).extracting(CreatedServiceCategory::id).contains(category.id());
        single.expectStatus().isOk();
    }
}
