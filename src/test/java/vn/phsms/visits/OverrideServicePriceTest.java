package vn.phsms.visits;

import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.fixedPriceService;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.visits.VisitsApi.addService;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestOverridePrice;
import static vn.phsms.visits.VisitsApi.requestServicesPerformed;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** Every test starts with an open walk-in Visit with one Service performed at 150,000 VND, at version 0. */
class OverrideServicePriceTest extends ApiTest {

    private UUID clinicId;
    private RestTestClient customerServiceStaff;
    private RestTestClient veterinarian;
    private UUID visitId;
    private UUID servicePerformedId;

    @BeforeEach
    void addServiceToWalkInVisit() {
        clinicId = createUniqueClinic();
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        veterinarian = asNewStaffMember("VETERINARIAN", clinicId);
        var petId = addPetOfNewCustomer(customerServiceStaff);
        visitId = startVisit(
                customerServiceStaff,
                clinicId,
                petId,
                createStaffMember("VETERINARIAN", clinicId).id());
        var serviceId = createService(
                        asFirstAdmin(), fixedPriceService(createUniqueServiceCategory(), uniqueServiceName(), 150_000))
                .id();
        servicePerformedId =
                addService(customerServiceStaff, visitId, serviceId).id();
    }

    @Test
    void veterinarian_overrides_the_price_of_a_service_performed_with_a_reason() {
        // given
        var override = Map.<String, Object>of("price", 90_000, "reason", "Second Pet of the same litter", "version", 0);

        // when
        var response = requestOverridePrice(veterinarian, visitId, servicePerformedId, override);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.listPrice")
                .isEqualTo(150_000)
                .jsonPath("$.price")
                .isEqualTo(90_000)
                .jsonPath("$.priceOverrideReason")
                .isEqualTo("Second Pet of the same litter")
                .jsonPath("$.version")
                .isEqualTo(1);
        requestServicesPerformed(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$[0].price")
                .isEqualTo(90_000)
                .jsonPath("$[0].priceOverrideReason")
                .isEqualTo("Second Pet of the same litter");
    }

    @Test
    void customer_service_staff_cannot_override_a_price() {
        // given
        var override = Map.<String, Object>of("price", 90_000, "reason", "Regular Customer", "version", 0);

        // when
        var response = requestOverridePrice(customerServiceStaff, visitId, servicePerformedId, override);

        // then
        expectForbidden(response);
        requestServicesPerformed(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$[0].price")
                .isEqualTo(150_000);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "CUSTOMER"})
    void only_veterinarians_override_a_price(String role) {
        // given
        var notAVeterinarian = signedInAs(role);

        // when
        var response = requestOverridePrice(
                notAVeterinarian,
                visitId,
                servicePerformedId,
                Map.of("price", 90_000, "reason", "Regular Customer", "version", 0));

        // then
        expectForbidden(response);
    }

    static Stream<Arguments> overridesWithoutAReasonOrAnAcceptedPrice() {
        return Stream.of(
                Arguments.of(Map.of("price", 90_000, "version", 0)),
                Arguments.of(Map.of("price", 90_000, "reason", " ", "version", 0)),
                Arguments.of(Map.of("price", 90_000, "reason", "x".repeat(501), "version", 0)),
                Arguments.of(Map.of("reason", "Regular Customer", "version", 0)),
                Arguments.of(Map.of("price", -1, "reason", "Regular Customer", "version", 0)),
                Arguments.of(Map.of("price", 1_000_000_001, "reason", "Regular Customer", "version", 0)),
                Arguments.of(Map.of("price", 90_000, "reason", "Regular Customer")));
    }

    @ParameterizedTest
    @MethodSource("overridesWithoutAReasonOrAnAcceptedPrice")
    void override_needs_a_reason_a_price_from_zero_to_a_billion_dong_and_a_version(Map<String, Object> override) {
        // given
        var unchanged = 150_000;

        // when
        var response = requestOverridePrice(veterinarian, visitId, servicePerformedId, override);

        // then
        expectRefused(response, 400, "validation-failed");
        requestServicesPerformed(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$[0].price")
                .isEqualTo(unchanged);
    }

    @Test
    void override_based_on_an_outdated_version_is_refused_as_concurrent_modification() {
        // given
        requestOverridePrice(
                        veterinarian,
                        visitId,
                        servicePerformedId,
                        Map.of("price", 90_000, "reason", "Regular Customer", "version", 0))
                .expectStatus()
                .isOk();

        // when
        var response = requestOverridePrice(
                veterinarian,
                visitId,
                servicePerformedId,
                Map.of("price", 50_000, "reason", "Second Pet", "version", 0));

        // then
        expectRefused(response, 409, "concurrent-modification");
    }

    @Test
    void price_at_a_completed_visit_cannot_be_overridden() {
        // given
        recordWeight(customerServiceStaff, visitId, 4.35);
        completeVisit(customerServiceStaff, visitId);

        // when
        var response = requestOverridePrice(
                veterinarian,
                visitId,
                servicePerformedId,
                Map.of("price", 90_000, "reason", "Regular Customer", "version", 0));

        // then
        expectRefused(response, 409, "visit-not-open");
    }

    @Test
    void veterinarian_cannot_override_a_price_at_another_clinic_or_of_an_unknown_service_performed() {
        // given
        var veterinarianOfAnotherClinic = asNewStaffMember("VETERINARIAN");
        var override = Map.<String, Object>of("price", 90_000, "reason", "Regular Customer", "version", 0);

        // when
        var anotherClinic = requestOverridePrice(veterinarianOfAnotherClinic, visitId, servicePerformedId, override);
        var unknown = requestOverridePrice(veterinarian, visitId, UUID.randomUUID(), override);

        // then
        expectRefused(anotherClinic, 404, "visit-not-found");
        expectRefused(unknown, 404, "service-performed-not-found");
    }
}
