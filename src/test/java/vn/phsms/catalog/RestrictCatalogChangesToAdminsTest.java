package vn.phsms.catalog;

import static vn.phsms.catalog.CatalogApi.DEACTIVATE_MEDICINE;
import static vn.phsms.catalog.CatalogApi.DEACTIVATE_SERVICE;
import static vn.phsms.catalog.CatalogApi.DEACTIVATE_VACCINE;
import static vn.phsms.catalog.CatalogApi.MEDICINE;
import static vn.phsms.catalog.CatalogApi.MEDICINES;
import static vn.phsms.catalog.CatalogApi.SERVICE;
import static vn.phsms.catalog.CatalogApi.SERVICES;
import static vn.phsms.catalog.CatalogApi.VACCINE;
import static vn.phsms.catalog.CatalogApi.VACCINES;
import static vn.phsms.catalog.CatalogApi.createMedicine;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.createVaccine;
import static vn.phsms.catalog.CatalogApi.fixedPriceService;
import static vn.phsms.catalog.CatalogApi.medicine;
import static vn.phsms.catalog.CatalogApi.requestCreateMedicine;
import static vn.phsms.catalog.CatalogApi.requestCreateService;
import static vn.phsms.catalog.CatalogApi.requestCreateVaccine;
import static vn.phsms.catalog.CatalogApi.requestDeactivate;
import static vn.phsms.catalog.CatalogApi.requestEdit;
import static vn.phsms.catalog.CatalogApi.uniqueMedicineName;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.catalog.CatalogApi.uniqueVaccineName;
import static vn.phsms.catalog.CatalogApi.vaccine;
import static vn.phsms.catalog.CatalogApi.vaccineEdit;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;

class RestrictCatalogChangesToAdminsTest extends ApiTest {

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF", "CUSTOMER"})
    void non_admin_is_forbidden_to_change_services_medicines_and_vaccines_which_stay_unchanged(String role) {
        // given
        var admin = asFirstAdmin();
        var serviceCategoryId = createUniqueServiceCategory();
        var serviceName = uniqueServiceName();
        var service = createService(admin, fixedPriceService(serviceCategoryId, serviceName, 1));
        var medicineName = uniqueMedicineName();
        var medicine = createMedicine(admin, medicine(medicineName, 1));
        var vaccineName = uniqueVaccineName();
        var vaccine = createVaccine(admin, vaccine(vaccineName, "DOG", 365, service.id()));
        var nonAdmin = signedInAs(role);

        // when
        var responses = List.of(
                requestCreateService(nonAdmin, fixedPriceService(serviceCategoryId, uniqueServiceName(), 1)),
                requestEdit(
                        nonAdmin,
                        SERVICE,
                        service.id(),
                        fixedPriceService(serviceCategoryId, uniqueServiceName(), 2),
                        service.version()),
                requestDeactivate(nonAdmin, DEACTIVATE_SERVICE, service.id()),
                requestCreateMedicine(nonAdmin, medicine(uniqueMedicineName(), 1)),
                requestEdit(nonAdmin, MEDICINE, medicine.id(), medicine(uniqueMedicineName(), 2), medicine.version()),
                requestDeactivate(nonAdmin, DEACTIVATE_MEDICINE, medicine.id()),
                requestCreateVaccine(nonAdmin, vaccine(uniqueVaccineName(), "DOG", 365, service.id())),
                requestEdit(
                        nonAdmin,
                        VACCINE,
                        vaccine.id(),
                        vaccineEdit(uniqueVaccineName(), 28, service.id()),
                        vaccine.version()),
                requestDeactivate(nonAdmin, DEACTIVATE_VACCINE, vaccine.id()));

        // then
        responses.forEach(ApiTest::expectForbidden);
        expectNamedAndActive(admin, SERVICE, service.id(), serviceName);
        expectNamedAndActive(admin, MEDICINE, medicine.id(), medicineName);
        expectNamedAndActive(admin, VACCINE, vaccine.id(), vaccineName);
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void staff_can_read_services_medicines_and_vaccines(String role) {
        // given
        var admin = asFirstAdmin();
        var service = createService(admin, fixedPriceService(createUniqueServiceCategory(), uniqueServiceName(), 1));
        var medicine = createMedicine(admin, medicine(uniqueMedicineName(), 1));
        var vaccine = createVaccine(admin, vaccine(uniqueVaccineName(), "CAT", 21, service.id()));
        var staffMember = signedInAs(role);

        // when
        var responses = readCatalog(staffMember, service.id(), medicine.id(), vaccine.id());

        // then
        responses.forEach(response -> response.expectStatus().isOk());
    }

    @Test
    void customer_is_forbidden_to_read_services_medicines_and_vaccines() {
        // given
        var admin = asFirstAdmin();
        var service = createService(admin, fixedPriceService(createUniqueServiceCategory(), uniqueServiceName(), 1));
        var medicine = createMedicine(admin, medicine(uniqueMedicineName(), 1));
        var vaccine = createVaccine(admin, vaccine(uniqueVaccineName(), "CAT", 21, service.id()));
        var customer = signedInAs("CUSTOMER");

        // when
        var responses = readCatalog(customer, service.id(), medicine.id(), vaccine.id());

        // then
        responses.forEach(ApiTest::expectForbidden);
    }

    private static List<ResponseSpec> readCatalog(
            RestTestClient client, UUID serviceId, UUID medicineId, UUID vaccineId) {
        return List.of(
                client.get().uri(SERVICES).exchange(),
                client.get().uri(SERVICE, serviceId).exchange(),
                client.get().uri(MEDICINES).exchange(),
                client.get().uri(MEDICINE, medicineId).exchange(),
                client.get().uri(VACCINES).exchange(),
                client.get().uri(VACCINE, vaccineId).exchange());
    }

    private static void expectNamedAndActive(RestTestClient admin, String path, UUID id, String name) {
        admin.get()
                .uri(path, id)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo(name)
                .jsonPath("$.active")
                .isEqualTo(true);
    }
}
