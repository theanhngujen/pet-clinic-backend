package vn.phsms.visits;

import static vn.phsms.catalog.CatalogApi.DEACTIVATE_SERVICE;
import static vn.phsms.catalog.CatalogApi.chooseServiceOfMicrochipImplants;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.createServiceRequiringAnesthesia;
import static vn.phsms.catalog.CatalogApi.requestDeactivate;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.catalog.CatalogApi.weightTier;
import static vn.phsms.catalog.CatalogApi.weightTierFrom;
import static vn.phsms.catalog.CatalogApi.weightTieredService;
import static vn.phsms.customers.MicrochipsApi.correctMicrochipNumber;
import static vn.phsms.customers.MicrochipsApi.uniqueMicrochipNumber;
import static vn.phsms.visits.VisitsApi.implantMicrochip;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestImplantMicrochip;
import static vn.phsms.visits.VisitsApi.requestRemoveService;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.test.json.JsonCompareMode;
import vn.phsms.visits.VisitsApi.ServicePerformed;

class BillMicrochipImplantTest extends WithVisitForImplant {

    @Test
    void implant_adds_the_chosen_service_to_the_visit_at_its_current_price() {
        // when
        var response = requestImplantMicrochip(veterinarian, visitId, Map.of("number", number));

        // then
        response.expectStatus().isCreated();
        servicesPerformed()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(1)
                .jsonPath("$[0].serviceId")
                .isEqualTo(serviceId.toString())
                .jsonPath("$[0].price")
                .isEqualTo(350_000)
                .jsonPath("$[0].addedByHand")
                .isEqualTo(false);
    }

    @Test
    void implant_is_refused_while_no_service_is_chosen() {
        // given
        chooseServiceOfMicrochipImplants(admin, null);

        // when
        var response = requestImplantMicrochip(veterinarian, visitId, Map.of("number", number));

        // then
        expectRefused(response, 409, "microchip-implant-service-not-chosen");
        expectNothingRecorded();
    }

    @Test
    void implant_is_refused_once_the_chosen_service_is_deactivated() {
        // given
        requestDeactivate(admin, DEACTIVATE_SERVICE, serviceId).expectStatus().isOk();

        // when
        var response = requestImplantMicrochip(veterinarian, visitId, Map.of("number", number));

        // then
        expectRefused(response, 409, "service-deactivated");
        expectNothingRecorded();
    }

    @Test
    void implant_billed_by_weight_tier_is_refused_before_the_weight_is_recorded() {
        // given
        chooseServicePricedByWeight();

        // when
        var response = requestImplantMicrochip(veterinarian, visitId, Map.of("number", number));

        // then
        expectRefused(response, 409, "weight-not-recorded");
        expectNothingRecorded();
    }

    @Test
    void implant_billed_by_weight_tier_charges_the_price_for_the_weight_at_the_visit() {
        // given
        chooseServicePricedByWeight();
        recordWeight(customerServiceStaff, visitId, 12.5);

        // when
        var response = requestImplantMicrochip(veterinarian, visitId, Map.of("number", number));

        // then
        response.expectStatus().isCreated();
        servicesPerformed().expectBody().jsonPath("$[0].price").isEqualTo(400_000);
    }

    @Test
    void implant_billed_as_a_service_that_requires_anesthesia_needs_an_anesthesia_consent() {
        // given
        chooseServiceOfMicrochipImplants(admin, createServiceRequiringAnesthesia(admin, createUniqueServiceCategory()));

        // when
        var response = requestImplantMicrochip(veterinarian, visitId, Map.of("number", number));

        // then
        expectRefused(response, 409, "anesthesia-consent-missing");
        expectNothingRecorded();
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN"})
    void service_an_implant_added_is_not_removed_from_the_visit(String role) {
        // given
        implantMicrochip(veterinarian, visitId, number);
        var added = servicesPerformed()
                .returnResult(new ParameterizedTypeReference<List<ServicePerformed>>() {})
                .getResponseBody()
                .getFirst();
        var staffMember = asNewStaffMember(role, clinicId);

        // when
        var response = requestRemoveService(staffMember, visitId, added.id());

        // then
        expectRefused(response, 409, "service-not-added-by-hand");
        expectRecords(servicesPerformed(), added.id());
    }

    @Test
    void correcting_the_number_later_leaves_the_services_of_the_visit_as_they_are() {
        // given
        implantMicrochip(veterinarian, visitId, number);
        var before = servicesPerformed().returnResult(String.class).getResponseBody();
        var correct = uniqueMicrochipNumber();

        // when
        correctMicrochipNumber(customerServiceStaff, petId, correct);

        // then
        pet().jsonPath("$.microchip.number").isEqualTo(correct);
        servicesPerformed().expectBody().jsonPath("$.length()").isEqualTo(1).json(before, JsonCompareMode.STRICT);
    }

    /** Bills implants as a Service of 300,000 VND below 10 kg and 400,000 VND from 10 kg up. */
    private void chooseServicePricedByWeight() {
        var pricedByWeight = weightTieredService(
                createUniqueServiceCategory(),
                uniqueServiceName(),
                List.of(weightTier("0", "10", 300_000), weightTierFrom("10", 400_000)));
        chooseServiceOfMicrochipImplants(
                admin, createService(admin, pricedByWeight).id());
    }
}
