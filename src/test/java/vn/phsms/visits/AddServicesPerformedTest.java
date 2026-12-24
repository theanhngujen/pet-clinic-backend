package vn.phsms.visits;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.catalog.CatalogApi.DEACTIVATE_SERVICE;
import static vn.phsms.catalog.CatalogApi.SERVICE;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.fixedPriceService;
import static vn.phsms.catalog.CatalogApi.requestDeactivate;
import static vn.phsms.catalog.CatalogApi.requestEdit;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.catalog.CatalogApi.weightTier;
import static vn.phsms.catalog.CatalogApi.weightTierFrom;
import static vn.phsms.catalog.CatalogApi.weightTieredService;
import static vn.phsms.clinics.ClinicsApi.requestDeactivateClinic;
import static vn.phsms.visits.VisitsApi.addService;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestAddService;
import static vn.phsms.visits.VisitsApi.requestOverridePrice;
import static vn.phsms.visits.VisitsApi.requestRecordWeight;
import static vn.phsms.visits.VisitsApi.requestServicesPerformed;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;

/** Every test starts with an open walk-in Visit whose weight is not recorded yet. */
class AddServicesPerformedTest extends ApiTest {

    private RestTestClient admin;
    private UUID serviceCategoryId;
    private UUID clinicId;
    private RestTestClient staffMember;
    private UUID visitId;

    @BeforeEach
    void startWalkInVisit() {
        admin = asFirstAdmin();
        serviceCategoryId = createUniqueServiceCategory();
        clinicId = createUniqueClinic();
        staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        var petId = addPetOfNewCustomer(staffMember);
        visitId = startVisit(
                staffMember,
                clinicId,
                petId,
                createStaffMember("VETERINARIAN", clinicId).id());
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN"})
    void adding_a_fixed_price_service_records_its_current_catalog_price(String role) {
        // given
        var name = uniqueServiceName();
        var serviceId = createService(admin, fixedPriceService(serviceCategoryId, name, 150_000))
                .id();
        var sameClinicStaff = asNewStaffMember(role, clinicId);

        // when
        var response = requestAddService(sameClinicStaff, visitId, serviceId);

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.serviceId")
                .isEqualTo(serviceId.toString())
                .jsonPath("$.serviceName")
                .isEqualTo(name)
                .jsonPath("$.listPrice")
                .isEqualTo(150_000)
                .jsonPath("$.price")
                .isEqualTo(150_000)
                .jsonPath("$.priceOverrideReason")
                .doesNotExist();
    }

    @ParameterizedTest
    @CsvSource({"4.99, 100000", "5, 150000", "12.5, 150000", "15, 200000", "60, 200000"})
    void adding_a_grooming_service_records_the_price_of_the_weight_tier_for_the_weight_at_the_visit(
            double weightKg, long expectedPrice) {
        // given
        var serviceId = createGroomingService();
        recordWeight(staffMember, visitId, weightKg);

        // when
        var response = requestAddService(staffMember, visitId, serviceId);

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.listPrice")
                .isEqualTo(expectedPrice)
                .jsonPath("$.price")
                .isEqualTo(expectedPrice);
    }

    @Test
    void grooming_service_cannot_be_added_before_the_weight_is_recorded() {
        // given
        var serviceId = createGroomingService();

        // when
        var response = requestAddService(staffMember, visitId, serviceId);

        // then
        expectRefused(response, 409, "weight-not-recorded");
        requestServicesPerformed(staffMember, visitId)
                .expectBody()
                .jsonPath("$")
                .isEmpty();
    }

    @Test
    void correcting_the_weight_reprices_grooming_services_at_the_weight_tier_of_the_new_weight() {
        // given
        var grooming = createGroomingService();
        var fixedPrice = createService(admin, fixedPriceService(serviceCategoryId, uniqueServiceName(), 150_000))
                .id();
        var version = recordWeight(staffMember, visitId, 4.35);
        addService(staffMember, visitId, grooming);
        clock.advance(Duration.ofMinutes(1));
        addService(staffMember, visitId, fixedPrice);

        // when
        var response = requestRecordWeight(staffMember, visitId, 12.5, version);

        // then
        response.expectStatus().isOk();
        requestServicesPerformed(staffMember, visitId)
                .expectBody()
                .jsonPath("$[0].serviceId")
                .isEqualTo(grooming.toString())
                .jsonPath("$[0].listPrice")
                .isEqualTo(150_000)
                .jsonPath("$[0].price")
                .isEqualTo(150_000)
                .jsonPath("$[1].serviceId")
                .isEqualTo(fixedPrice.toString())
                .jsonPath("$[1].price")
                .isEqualTo(150_000);
    }

    @RepeatedTest(value = 5, failureThreshold = 1)
    void grooming_service_added_while_the_weight_is_corrected_takes_the_price_of_the_new_weight() throws Exception {
        // given
        var grooming = createGroomingService();
        var version = recordWeight(staffMember, visitId, 4.35);
        Callable<String> adding = () -> statusOf(requestAddService(staffMember, visitId, grooming));
        Callable<String> correcting = () -> statusOf(requestRecordWeight(staffMember, visitId, 20, version));

        // when
        var answers = atOnce(List.of(adding, correcting));

        // then
        assertThat(answers).containsExactly("201 CREATED", "200 OK");
        requestServicesPerformed(staffMember, visitId)
                .expectBody()
                .jsonPath("$[0].price")
                .isEqualTo(200_000);
    }

    @Test
    void price_a_veterinarian_overrode_stays_when_the_weight_is_corrected() {
        // given
        var grooming = createGroomingService();
        var version = recordWeight(staffMember, visitId, 4.35);
        var performed = addService(staffMember, visitId, grooming);
        requestOverridePrice(
                        asNewStaffMember("VETERINARIAN", clinicId),
                        visitId,
                        performed.id(),
                        Map.of("price", 80_000, "reason", "Regular Customer", "version", performed.version()))
                .expectStatus()
                .isOk();

        // when
        var response = requestRecordWeight(staffMember, visitId, 20, version);

        // then
        response.expectStatus().isOk();
        requestServicesPerformed(staffMember, visitId)
                .expectBody()
                .jsonPath("$[0].listPrice")
                .isEqualTo(200_000)
                .jsonPath("$[0].price")
                .isEqualTo(80_000)
                .jsonPath("$[0].priceOverrideReason")
                .isEqualTo("Regular Customer");
    }

    @Test
    void correcting_the_weight_reprices_a_grooming_service_deactivated_since_it_was_performed() {
        // given
        var grooming = createGroomingService();
        var version = recordWeight(staffMember, visitId, 4.35);
        addService(staffMember, visitId, grooming);
        requestDeactivate(admin, DEACTIVATE_SERVICE, grooming).expectStatus().isOk();

        // when
        var response = requestRecordWeight(staffMember, visitId, 20, version);

        // then
        response.expectStatus().isOk();
        requestServicesPerformed(staffMember, visitId)
                .expectBody()
                .jsonPath("$[0].price")
                .isEqualTo(200_000);
    }

    @Test
    void later_catalog_price_changes_do_not_change_the_services_performed() {
        // given
        var name = uniqueServiceName();
        var service = createService(admin, fixedPriceService(serviceCategoryId, name, 150_000));
        var grooming = createGroomingService();
        recordWeight(staffMember, visitId, 4.35);
        addService(staffMember, visitId, service.id());
        clock.advance(Duration.ofMinutes(1));
        addService(staffMember, visitId, grooming);

        // when
        requestEdit(admin, SERVICE, service.id(), fixedPriceService(serviceCategoryId, "Renamed", 999_000), 0)
                .expectStatus()
                .isOk();
        requestEdit(
                        admin,
                        SERVICE,
                        grooming,
                        weightTieredService(serviceCategoryId, "Renamed", List.of(weightTierFrom("0", 999_000))),
                        0)
                .expectStatus()
                .isOk();

        // then
        requestServicesPerformed(staffMember, visitId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(2)
                .jsonPath("$[0].serviceId")
                .isEqualTo(service.id().toString())
                .jsonPath("$[0].serviceName")
                .isEqualTo(name)
                .jsonPath("$[0].price")
                .isEqualTo(150_000)
                .jsonPath("$[1].serviceId")
                .isEqualTo(grooming.toString())
                .jsonPath("$[1].price")
                .isEqualTo(100_000);
    }

    @Test
    void deactivated_or_unknown_service_cannot_be_added() {
        // given
        var serviceId = createService(admin, fixedPriceService(serviceCategoryId, uniqueServiceName(), 150_000))
                .id();
        requestDeactivate(admin, DEACTIVATE_SERVICE, serviceId).expectStatus().isOk();

        // when
        var deactivated = requestAddService(staffMember, visitId, serviceId);
        var unknown = requestAddService(staffMember, visitId, UUID.randomUUID());

        // then
        expectRefused(deactivated, 409, "service-deactivated");
        expectRefused(unknown, 404, "service-not-found");
    }

    @Test
    void service_cannot_be_added_to_a_completed_visit() {
        // given
        var serviceId = createService(admin, fixedPriceService(serviceCategoryId, uniqueServiceName(), 150_000))
                .id();
        recordWeight(staffMember, visitId, 4.35);
        completeVisit(staffMember, visitId);

        // when
        var response = requestAddService(staffMember, visitId, serviceId);

        // then
        expectRefused(response, 409, "visit-not-open");
    }

    @Test
    void staff_cannot_reach_the_services_performed_at_a_visit_of_another_clinic() {
        // given
        var serviceId = createService(admin, fixedPriceService(serviceCategoryId, uniqueServiceName(), 150_000))
                .id();
        var staffOfAnotherClinic = asNewStaffMember("VETERINARIAN");

        // when
        var add = requestAddService(staffOfAnotherClinic, visitId, serviceId);
        var list = requestServicesPerformed(staffOfAnotherClinic, visitId);
        var unknown = requestAddService(staffMember, UUID.randomUUID(), serviceId);

        // then
        expectRefused(add, 404, "visit-not-found");
        expectRefused(list, 404, "visit-not-found");
        expectRefused(unknown, 404, "visit-not-found");
    }

    @Test
    void service_must_be_given() {
        // given
        Map<String, Object> withoutService = Map.of();

        // when
        var response = requestAddService(staffMember, visitId, withoutService);

        // then
        expectRefused(response, 400, "validation-failed");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "CUSTOMER"})
    void only_staff_of_a_clinic_add_services_performed(String role) {
        // given
        var notStaffOfAClinic = signedInAs(role);

        // when
        var response = requestAddService(notStaffOfAClinic, visitId, UUID.randomUUID());

        // then
        expectForbidden(response);
    }

    @Test
    void customer_cannot_read_the_services_performed_at_a_visit() {
        // given
        var customer = signedInAs("CUSTOMER");

        // when
        var response = requestServicesPerformed(customer, visitId);

        // then
        expectForbidden(response);
    }

    @Test
    void admin_reads_the_services_performed_at_a_visit_of_a_deactivated_clinic() {
        // given
        var serviceId = createService(admin, fixedPriceService(serviceCategoryId, uniqueServiceName(), 150_000))
                .id();
        var performed = addService(staffMember, visitId, serviceId);
        requestDeactivateClinic(admin, clinicId).expectStatus().isOk();

        // when
        var response = requestServicesPerformed(admin, visitId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[0].id")
                .isEqualTo(performed.id().toString());
    }

    @Test
    void admin_reads_the_services_performed_at_the_visits_of_every_clinic_as_its_staff_do() {
        // given
        var serviceId = createService(admin, fixedPriceService(serviceCategoryId, uniqueServiceName(), 150_000))
                .id();
        addService(staffMember, visitId, serviceId);
        var otherClinicId = createUniqueClinic();
        var staffOfOtherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF", otherClinicId);
        var otherVisitId = startVisit(
                staffOfOtherClinic,
                otherClinicId,
                addPetOfNewCustomer(staffOfOtherClinic),
                createStaffMember("VETERINARIAN", otherClinicId).id());
        addService(staffOfOtherClinic, otherVisitId, serviceId);

        // when
        var services = requestServicesPerformed(admin, visitId);
        var otherServices = requestServicesPerformed(admin, otherVisitId);
        var ofUnknownVisit = requestServicesPerformed(admin, UUID.randomUUID());

        // then
        expectSameRecords(services, requestServicesPerformed(staffMember, visitId));
        expectSameRecords(otherServices, requestServicesPerformed(staffOfOtherClinic, otherVisitId));
        expectRefused(ofUnknownVisit, 404, "visit-not-found");
    }

    private static String statusOf(ResponseSpec response) {
        return response.returnResult(String.class).getStatus().toString();
    }

    /** A grooming Service at 100,000 VND below 5 kg, 150,000 VND below 15 kg, and 200,000 VND from 15 kg up. */
    private UUID createGroomingService() {
        return createService(
                        admin,
                        weightTieredService(
                                serviceCategoryId,
                                uniqueServiceName(),
                                List.of(
                                        weightTier("0", "5", 100_000),
                                        weightTier("5", "15", 150_000),
                                        weightTierFrom("15", 200_000))))
                .id();
    }
}
