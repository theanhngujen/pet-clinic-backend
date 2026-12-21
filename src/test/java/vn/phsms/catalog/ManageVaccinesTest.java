package vn.phsms.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.catalog.CatalogApi.DEACTIVATE_VACCINE;
import static vn.phsms.catalog.CatalogApi.VACCINE;
import static vn.phsms.catalog.CatalogApi.VACCINES;
import static vn.phsms.catalog.CatalogApi.createVaccine;
import static vn.phsms.catalog.CatalogApi.requestCreateVaccine;
import static vn.phsms.catalog.CatalogApi.requestDeactivate;
import static vn.phsms.catalog.CatalogApi.requestEdit;
import static vn.phsms.catalog.CatalogApi.uniqueVaccineName;
import static vn.phsms.catalog.CatalogApi.vaccine;
import static vn.phsms.catalog.CatalogApi.vaccineEdit;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.ParameterizedTypeReference;
import vn.phsms.catalog.CatalogApi.Created;
import vn.phsms.support.ApiTest;

class ManageVaccinesTest extends ApiTest {

    @Test
    void admin_creates_a_vaccine_for_a_species_with_a_default_interval_to_the_next_dose() {
        // given
        var admin = asFirstAdmin();
        var name = uniqueVaccineName();

        // when
        var created = requestCreateVaccine(admin, vaccine(name, "DOG", 365));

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
                .jsonPath("$.species")
                .isEqualTo("DOG")
                .jsonPath("$.nextDoseIntervalDays")
                .isEqualTo(365)
                .jsonPath("$.active")
                .isEqualTo(true);
    }

    @Test
    void admin_lists_vaccines_by_name_including_the_ones_they_created() {
        // given
        var admin = asFirstAdmin();
        var suffix = uniqueVaccineName();
        var second = createVaccine(admin, vaccine("B " + suffix, "CAT", 21));
        var first = createVaccine(admin, vaccine("A " + suffix, "DOG", 21));

        // when
        var response = admin.get().uri(VACCINES).exchange();

        // then
        var listed = response.expectStatus()
                .isOk()
                .returnResult(new ParameterizedTypeReference<List<Created>>() {})
                .getResponseBody();
        assertThat(listed).extracting(Created::id).containsSubsequence(first.id(), second.id());
    }

    @Test
    void admin_edits_the_name_and_interval_of_a_vaccine_which_keeps_its_species() {
        // given
        var admin = asFirstAdmin();
        var created = createVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 21));
        var edit = vaccineEdit(uniqueVaccineName(), 28);

        // when
        var response = requestEdit(admin, VACCINE, created.id(), edit, created.version());

        // then
        response.expectStatus().isOk();
        admin.get()
                .uri(VACCINE, created.id())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo(edit.get("name"))
                .jsonPath("$.species")
                .isEqualTo("DOG")
                .jsonPath("$.nextDoseIntervalDays")
                .isEqualTo(28);
    }

    @Test
    void edit_that_changes_the_species_of_a_vaccine_is_refused() {
        // given
        var admin = asFirstAdmin();
        var created = createVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 21));

        // when
        var response =
                requestEdit(admin, VACCINE, created.id(), vaccine(uniqueVaccineName(), "CAT", 21), created.version());

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("malformed-request");
        admin.get()
                .uri(VACCINE, created.id())
                .exchange()
                .expectBody()
                .jsonPath("$.species")
                .isEqualTo("DOG");
    }

    @Test
    void editing_a_vaccine_based_on_an_outdated_version_is_refused_as_concurrent_modification() {
        // given
        var admin = asFirstAdmin();
        var created = createVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 21));
        requestEdit(admin, VACCINE, created.id(), vaccineEdit(uniqueVaccineName(), 28), created.version())
                .expectStatus()
                .isOk();

        // when
        var response =
                requestEdit(admin, VACCINE, created.id(), vaccineEdit(uniqueVaccineName(), 35), created.version());

        // then
        response.expectStatus().isEqualTo(409).expectBody().jsonPath("$.code").isEqualTo("concurrent-modification");
    }

    @Test
    void editing_an_unknown_vaccine_answers_vaccine_not_found() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = requestEdit(admin, VACCINE, UUID.randomUUID(), vaccineEdit(uniqueVaccineName(), 21), 0);

        // then
        response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("vaccine-not-found");
    }

    @Test
    void vaccine_for_a_species_other_than_dogs_and_cats_is_refused() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = requestCreateVaccine(admin, vaccine(uniqueVaccineName(), "RABBIT", 365));

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("species-not-supported");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void vaccine_whose_interval_to_the_next_dose_is_not_positive_is_refused(int nextDoseIntervalDays) {
        // given
        var admin = asFirstAdmin();

        // when
        var response = requestCreateVaccine(admin, vaccine(uniqueVaccineName(), "CAT", nextDoseIntervalDays));

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("validation-failed");
    }

    @Test
    void deactivated_vaccine_stays_readable_and_listed_but_is_flagged_inactive() {
        // given
        var admin = asFirstAdmin();
        var created = createVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 365));

        // when
        var response = requestDeactivate(admin, DEACTIVATE_VACCINE, created.id());

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.active").isEqualTo(false);
        admin.get()
                .uri(VACCINE, created.id())
                .exchange()
                .expectBody()
                .jsonPath("$.active")
                .isEqualTo(false);
        admin.get()
                .uri(VACCINES)
                .exchange()
                .expectBody()
                .jsonPath("$[?(@.id == '" + created.id() + "')].active")
                .isEqualTo(List.of(false));
    }
}
