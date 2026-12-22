package vn.phsms.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.catalog.CatalogApi.DEACTIVATE_SERVICE;
import static vn.phsms.catalog.CatalogApi.DEACTIVATE_VACCINE;
import static vn.phsms.catalog.CatalogApi.VACCINE;
import static vn.phsms.catalog.CatalogApi.VACCINES;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.createVaccine;
import static vn.phsms.catalog.CatalogApi.fixedPriceService;
import static vn.phsms.catalog.CatalogApi.requestCreateVaccine;
import static vn.phsms.catalog.CatalogApi.requestDeactivate;
import static vn.phsms.catalog.CatalogApi.requestEdit;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.catalog.CatalogApi.uniqueVaccineName;
import static vn.phsms.catalog.CatalogApi.vaccine;
import static vn.phsms.catalog.CatalogApi.vaccineEdit;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.ParameterizedTypeReference;
import vn.phsms.catalog.CatalogApi.Created;
import vn.phsms.support.ApiTest;

/** Every test starts with an active Service that Vaccinations can be billed as. */
class ManageVaccinesTest extends ApiTest {

    private UUID serviceId;

    @BeforeEach
    void createServiceToBillVaccinationsAs() {
        serviceId = createUniqueService();
    }

    @Test
    void admin_creates_a_vaccine_for_a_species_with_a_default_interval_to_the_next_dose() {
        // given
        var admin = asFirstAdmin();
        var name = uniqueVaccineName();

        // when
        var created = requestCreateVaccine(admin, vaccine(name, "DOG", 365, serviceId));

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
                .jsonPath("$.serviceId")
                .isEqualTo(serviceId.toString())
                .jsonPath("$.active")
                .isEqualTo(true);
    }

    @Test
    void admin_lists_vaccines_by_name_including_the_ones_they_created() {
        // given
        var admin = asFirstAdmin();
        var suffix = uniqueVaccineName();
        var second = createVaccine(admin, vaccine("B " + suffix, "CAT", 21, serviceId));
        var first = createVaccine(admin, vaccine("A " + suffix, "DOG", 21, serviceId));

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
    void admin_edits_the_name_interval_and_service_of_a_vaccine_which_keeps_its_species() {
        // given
        var admin = asFirstAdmin();
        var created = createVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 21, serviceId));
        var anotherServiceId = createUniqueService();
        var edit = vaccineEdit(uniqueVaccineName(), 28, anotherServiceId);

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
                .isEqualTo(28)
                .jsonPath("$.serviceId")
                .isEqualTo(anotherServiceId.toString());
    }

    @Test
    void edit_that_changes_the_species_of_a_vaccine_is_refused() {
        // given
        var admin = asFirstAdmin();
        var created = createVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 21, serviceId));

        // when
        var response = requestEdit(
                admin, VACCINE, created.id(), vaccine(uniqueVaccineName(), "CAT", 21, serviceId), created.version());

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
        var created = createVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 21, serviceId));
        requestEdit(admin, VACCINE, created.id(), vaccineEdit(uniqueVaccineName(), 28, serviceId), created.version())
                .expectStatus()
                .isOk();

        // when
        var response = requestEdit(
                admin, VACCINE, created.id(), vaccineEdit(uniqueVaccineName(), 35, serviceId), created.version());

        // then
        response.expectStatus().isEqualTo(409).expectBody().jsonPath("$.code").isEqualTo("concurrent-modification");
    }

    @Test
    void editing_an_unknown_vaccine_answers_vaccine_not_found() {
        // given
        var admin = asFirstAdmin();

        // when
        var response =
                requestEdit(admin, VACCINE, UUID.randomUUID(), vaccineEdit(uniqueVaccineName(), 21, serviceId), 0);

        // then
        response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("vaccine-not-found");
    }

    @Test
    void vaccine_for_a_species_other_than_dogs_and_cats_is_refused() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = requestCreateVaccine(admin, vaccine(uniqueVaccineName(), "RABBIT", 365, serviceId));

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("species-not-supported");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 36_501})
    void vaccine_whose_interval_to_the_next_dose_is_not_within_a_day_and_a_hundred_years_is_refused(
            int nextDoseIntervalDays) {
        // given
        var admin = asFirstAdmin();

        // when
        var response =
                requestCreateVaccine(admin, vaccine(uniqueVaccineName(), "CAT", nextDoseIntervalDays, serviceId));

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("validation-failed");
    }

    @Test
    void deactivated_vaccine_stays_readable_and_listed_but_is_flagged_inactive() {
        // given
        var admin = asFirstAdmin();
        var created = createVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 365, serviceId));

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

    @Test
    void vaccine_must_name_the_service_its_vaccinations_are_billed_as() {
        // given
        var admin = asFirstAdmin();
        var vaccine = createVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 365, serviceId));
        Map<String, Object> withoutService =
                Map.of("name", uniqueVaccineName(), "species", "DOG", "nextDoseIntervalDays", 365);
        Map<String, Object> editWithoutService = Map.of("name", uniqueVaccineName(), "nextDoseIntervalDays", 365);

        // when
        var create = requestCreateVaccine(admin, withoutService);
        var edit = requestEdit(admin, VACCINE, vaccine.id(), editWithoutService, vaccine.version());

        // then
        expectRefused(create, 400, "validation-failed");
        expectRefused(edit, 400, "validation-failed");
    }

    @Test
    void vaccine_cannot_be_billed_as_an_unknown_or_deactivated_service() {
        // given
        var admin = asFirstAdmin();
        var vaccine = createVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 365, serviceId));
        var deactivated = createUniqueService();
        requestDeactivate(admin, DEACTIVATE_SERVICE, deactivated).expectStatus().isOk();
        var unknown = UUID.randomUUID();

        // when
        var createWithUnknown = requestCreateVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 365, unknown));
        var createWithDeactivated = requestCreateVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 365, deactivated));
        var editToUnknown = requestEdit(
                admin, VACCINE, vaccine.id(), vaccineEdit(uniqueVaccineName(), 365, unknown), vaccine.version());
        var editToDeactivated = requestEdit(
                admin, VACCINE, vaccine.id(), vaccineEdit(uniqueVaccineName(), 365, deactivated), vaccine.version());

        // then
        expectRefused(createWithUnknown, 404, "service-not-found");
        expectRefused(createWithDeactivated, 409, "service-deactivated");
        expectRefused(editToUnknown, 404, "service-not-found");
        expectRefused(editToDeactivated, 409, "service-deactivated");
        admin.get()
                .uri(VACCINE, vaccine.id())
                .exchange()
                .expectBody()
                .jsonPath("$.serviceId")
                .isEqualTo(serviceId.toString());
    }

    @Test
    void edit_that_keeps_a_service_deactivated_since_is_refused() {
        // given
        var admin = asFirstAdmin();
        var vaccine = createVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 365, serviceId));
        requestDeactivate(admin, DEACTIVATE_SERVICE, serviceId).expectStatus().isOk();

        // when
        var response = requestEdit(
                admin, VACCINE, vaccine.id(), vaccineEdit(uniqueVaccineName(), 365, serviceId), vaccine.version());

        // then
        expectRefused(response, 409, "service-deactivated");
    }

    private UUID createUniqueService() {
        return createService(
                        asFirstAdmin(), fixedPriceService(createUniqueServiceCategory(), uniqueServiceName(), 150_000))
                .id();
    }
}
