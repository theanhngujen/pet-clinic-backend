package vn.phsms.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.catalog.CatalogApi.DEACTIVATE_MEDICINE;
import static vn.phsms.catalog.CatalogApi.MEDICINE;
import static vn.phsms.catalog.CatalogApi.MEDICINES;
import static vn.phsms.catalog.CatalogApi.createMedicine;
import static vn.phsms.catalog.CatalogApi.medicine;
import static vn.phsms.catalog.CatalogApi.requestCreateMedicine;
import static vn.phsms.catalog.CatalogApi.requestDeactivate;
import static vn.phsms.catalog.CatalogApi.requestEdit;
import static vn.phsms.catalog.CatalogApi.uniqueMedicineName;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.ParameterizedTypeReference;
import vn.phsms.catalog.CatalogApi.Created;
import vn.phsms.support.ApiTest;

class ManageMedicinesTest extends ApiTest {

    @Test
    void admin_creates_a_medicine_with_a_price_and_reads_it_back() {
        // given
        var admin = asFirstAdmin();
        var name = uniqueMedicineName();

        // when
        var created = requestCreateMedicine(admin, medicine(name, 12_000));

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
                .jsonPath("$.name")
                .isEqualTo(name)
                .jsonPath("$.price")
                .isEqualTo(12_000)
                .jsonPath("$.active")
                .isEqualTo(true);
    }

    @Test
    void admin_lists_medicines_by_name_including_the_ones_they_created() {
        // given
        var admin = asFirstAdmin();
        var suffix = uniqueMedicineName();
        var second = createMedicine(admin, medicine("B " + suffix, 1));
        var first = createMedicine(admin, medicine("A " + suffix, 1));

        // when
        var response = admin.get().uri(MEDICINES).exchange();

        // then
        var listed = response.expectStatus()
                .isOk()
                .returnResult(new ParameterizedTypeReference<List<Created>>() {})
                .getResponseBody();
        assertThat(listed).extracting(Created::id).containsSubsequence(first.id(), second.id());
    }

    @Test
    void admin_edits_the_name_and_price_of_a_medicine() {
        // given
        var admin = asFirstAdmin();
        var created = createMedicine(admin, medicine(uniqueMedicineName(), 12_000));
        var newName = uniqueMedicineName();

        // when
        var response = requestEdit(admin, MEDICINE, created.id(), medicine(newName, 15_000), created.version());

        // then
        response.expectStatus().isOk();
        admin.get()
                .uri(MEDICINE, created.id())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo(newName)
                .jsonPath("$.price")
                .isEqualTo(15_000);
    }

    @Test
    void editing_a_medicine_based_on_an_outdated_version_is_refused_as_concurrent_modification() {
        // given
        var admin = asFirstAdmin();
        var created = createMedicine(admin, medicine(uniqueMedicineName(), 1));
        requestEdit(admin, MEDICINE, created.id(), medicine(uniqueMedicineName(), 2), created.version())
                .expectStatus()
                .isOk();

        // when
        var response = requestEdit(admin, MEDICINE, created.id(), medicine(uniqueMedicineName(), 3), created.version());

        // then
        response.expectStatus().isEqualTo(409).expectBody().jsonPath("$.code").isEqualTo("concurrent-modification");
    }

    @Test
    void editing_an_unknown_medicine_answers_medicine_not_found() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = requestEdit(admin, MEDICINE, UUID.randomUUID(), medicine(uniqueMedicineName(), 1), 0);

        // then
        response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("medicine-not-found");
    }

    @ParameterizedTest
    @ValueSource(longs = {-1, 1_000_000_001})
    void medicine_whose_price_is_negative_or_above_a_billion_dong_is_refused(long price) {
        // given
        var admin = asFirstAdmin();

        // when
        var response = requestCreateMedicine(admin, medicine(uniqueMedicineName(), price));

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("validation-failed");
    }

    @Test
    void deactivated_medicine_stays_readable_and_listed_but_is_flagged_inactive() {
        // given
        var admin = asFirstAdmin();
        var created = createMedicine(admin, medicine(uniqueMedicineName(), 1));

        // when
        var response = requestDeactivate(admin, DEACTIVATE_MEDICINE, created.id());

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.active").isEqualTo(false);
        admin.get()
                .uri(MEDICINE, created.id())
                .exchange()
                .expectBody()
                .jsonPath("$.active")
                .isEqualTo(false);
        admin.get()
                .uri(MEDICINES)
                .exchange()
                .expectBody()
                .jsonPath("$[?(@.id == '" + created.id() + "')].active")
                .isEqualTo(List.of(false));
    }
}
