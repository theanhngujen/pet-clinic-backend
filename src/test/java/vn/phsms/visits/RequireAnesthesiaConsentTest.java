package vn.phsms.visits;

import static vn.phsms.catalog.CatalogApi.DEACTIVATE_SERVICE;
import static vn.phsms.catalog.CatalogApi.SERVICE;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.createServiceRequiringAnesthesia;
import static vn.phsms.catalog.CatalogApi.createVaccine;
import static vn.phsms.catalog.CatalogApi.fixedPriceService;
import static vn.phsms.catalog.CatalogApi.requestDeactivate;
import static vn.phsms.catalog.CatalogApi.requestEdit;
import static vn.phsms.catalog.CatalogApi.requiringAnesthesia;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.catalog.CatalogApi.uniqueVaccineName;
import static vn.phsms.catalog.CatalogApi.vaccine;
import static vn.phsms.catalog.CatalogApi.weightTierFrom;
import static vn.phsms.catalog.CatalogApi.weightTieredService;
import static vn.phsms.visits.VisitsApi.addService;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.recordAnesthesiaConsent;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestAddService;
import static vn.phsms.visits.VisitsApi.requestCompleteVisit;
import static vn.phsms.visits.VisitsApi.requestPetVaccinations;
import static vn.phsms.visits.VisitsApi.requestServicesPerformed;
import static vn.phsms.visits.VisitsApi.requestVaccinate;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** Every test starts with an open walk-in Visit of a dog, and dental cleaning, a Service that requires anesthesia. */
class RequireAnesthesiaConsentTest extends ApiTest {

    private RestTestClient admin;
    private UUID clinicId;
    private RestTestClient customerServiceStaff;
    private UUID petId;
    private UUID visitId;
    private UUID dentalCleaning;

    @BeforeEach
    void startWalkInVisit() {
        admin = asFirstAdmin();
        clinicId = createUniqueClinic();
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        petId = addPetOfNewCustomer(customerServiceStaff);
        visitId = startVisit(
                customerServiceStaff,
                clinicId,
                petId,
                createStaffMember("VETERINARIAN", clinicId).id());
        dentalCleaning = createServiceRequiringAnesthesia(admin, createUniqueServiceCategory());
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN"})
    void service_that_requires_anesthesia_is_refused_without_an_anesthesia_consent(String role) {
        // given
        var staffMember = asNewStaffMember(role, clinicId);

        // when
        var response = requestAddService(staffMember, visitId, dentalCleaning);

        // then
        expectRefused(response, 409, "anesthesia-consent-missing");
        expectRecords(requestServicesPerformed(staffMember, visitId));
    }

    @Test
    void vaccination_billed_as_a_service_that_requires_anesthesia_is_refused_without_an_anesthesia_consent() {
        // given
        var veterinarian = asNewStaffMember("VETERINARIAN", clinicId);
        var vaccineId = createVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 21, dentalCleaning))
                .id();

        // when
        var response = requestVaccinate(veterinarian, visitId, vaccineId);

        // then
        expectRefused(response, 409, "anesthesia-consent-missing");
        expectRecords(requestPetVaccinations(veterinarian, petId));
        expectRecords(requestServicesPerformed(veterinarian, visitId));
    }

    @Test
    void vaccination_billed_as_a_service_that_requires_anesthesia_is_recorded_with_an_anesthesia_consent()
            throws Exception {
        // given
        var veterinarian = asNewStaffMember("VETERINARIAN", clinicId);
        var vaccineId = createVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 21, dentalCleaning))
                .id();
        recordAnesthesiaConsent(veterinarian, visitId, "Nguyễn Thị Hoa");

        // when
        var response = requestVaccinate(veterinarian, visitId, vaccineId);

        // then
        response.expectStatus().isCreated();
    }

    @Test
    void deactivated_service_and_one_that_needs_the_weight_are_refused_for_that_first() {
        // given
        var pricedByWeight = createService(
                        admin,
                        requiringAnesthesia(weightTieredService(
                                createUniqueServiceCategory(), uniqueServiceName(), List.of(weightTierFrom("0", 1)))))
                .id();
        requestDeactivate(admin, DEACTIVATE_SERVICE, dentalCleaning)
                .expectStatus()
                .isOk();

        // when
        var deactivated = requestAddService(customerServiceStaff, visitId, dentalCleaning);
        var withoutWeight = requestAddService(customerServiceStaff, visitId, pricedByWeight);

        // then
        expectRefused(deactivated, 409, "service-deactivated");
        expectRefused(withoutWeight, 409, "weight-not-recorded");
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN"})
    void service_that_requires_anesthesia_is_added_once_the_visit_has_an_anesthesia_consent(String role)
            throws Exception {
        // given
        recordAnesthesiaConsent(customerServiceStaff, visitId, "Nguyễn Thị Hoa");

        // when
        var performed = addService(asNewStaffMember(role, clinicId), visitId, dentalCleaning);

        // then
        expectRecords(requestServicesPerformed(customerServiceStaff, visitId), performed.id());
    }

    @Test
    void anesthesia_consent_that_replaced_another_covers_the_visit_too() throws Exception {
        // given
        recordAnesthesiaConsent(customerServiceStaff, visitId, "Nguyễn Thị Hao");
        recordAnesthesiaConsent(customerServiceStaff, visitId, "Nguyễn Thị Hoa");

        // when
        var response = requestAddService(customerServiceStaff, visitId, dentalCleaning);

        // then
        response.expectStatus().isCreated();
    }

    @Test
    void anesthesia_consent_of_another_visit_of_the_pet_does_not_count() throws Exception {
        // given
        var earlierVisitId = visitId;
        recordAnesthesiaConsent(customerServiceStaff, earlierVisitId, "Nguyễn Thị Hoa");
        var laterVisitId = startVisit(
                customerServiceStaff,
                clinicId,
                petId,
                createStaffMember("VETERINARIAN", clinicId).id());

        // when
        var response = requestAddService(customerServiceStaff, laterVisitId, dentalCleaning);

        // then
        expectRefused(response, 409, "anesthesia-consent-missing");
    }

    @Test
    void completed_visit_refuses_the_service_with_visit_not_open() {
        // given
        recordWeight(customerServiceStaff, visitId, 4.35);
        completeVisit(customerServiceStaff, visitId);

        // when
        var response = requestAddService(customerServiceStaff, visitId, dentalCleaning);

        // then
        expectRefused(response, 409, "visit-not-open");
    }

    @Test
    void marking_a_service_later_leaves_the_visits_it_was_added_to_as_they_are() {
        // given
        Map<String, Object> earCleaning =
                fixedPriceService(createUniqueServiceCategory(), uniqueServiceName(), 200_000);
        var service = createService(admin, earCleaning);
        var performed = addService(customerServiceStaff, visitId, service.id());

        // when
        requestEdit(admin, SERVICE, service.id(), requiringAnesthesia(earCleaning), service.version())
                .expectStatus()
                .isOk();

        // then
        expectRecords(requestServicesPerformed(customerServiceStaff, visitId), performed.id());
        expectRefused(
                requestAddService(customerServiceStaff, visitId, service.id()), 409, "anesthesia-consent-missing");
        recordWeight(customerServiceStaff, visitId, 4.35);
        requestCompleteVisit(customerServiceStaff, visitId).expectStatus().isOk();
        expectRecords(requestServicesPerformed(customerServiceStaff, visitId), performed.id());
    }
}
