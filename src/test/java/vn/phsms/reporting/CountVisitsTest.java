package vn.phsms.reporting;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.createServiceCategory;
import static vn.phsms.catalog.CatalogApi.fixedPriceService;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;
import static vn.phsms.reporting.ReportsApi.requestVisitCounts;
import static vn.phsms.visits.VisitsApi.addService;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.removeService;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;

/** Every test starts at 09:00 in Vietnam on Monday 1 June 2026 with a Clinic that has no Visits. */
class CountVisitsTest extends ApiTest {

    private String clinicName;
    private UUID clinicId;
    private String groomingName;
    private UUID grooming;
    private String treatmentName;
    private UUID treatment;

    @BeforeEach
    void createClinicAndServiceCategories() {
        var admin = asFirstAdmin();
        clinicName = uniqueClinicName();
        clinicId = createClinic(admin, clinicName).id();
        groomingName = "Grooming " + UUID.randomUUID();
        grooming = createServiceCategory(admin, groomingName).id();
        treatmentName = "Treatment " + UUID.randomUUID();
        treatment = createServiceCategory(admin, treatmentName).id();
    }

    @Test
    void admin_sees_the_visits_of_each_service_category_open_and_completed() {
        // given
        visitWithServicesOf(clinicId, grooming);
        var completed = visitWithServicesOf(clinicId, grooming);
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        recordWeight(customerServiceStaff, completed, 4.35);
        completeVisit(customerServiceStaff, completed);
        visitWithServicesOf(clinicId, treatment);

        // when
        var response = requestVisitCounts(asFirstAdmin(), "2026-06-01", "2026-06-01");

        // then
        assertThat(countsOf(List.of(clinicId), response))
                .containsExactly(
                        new VisitCount(clinicId, clinicName, grooming, groomingName, 2),
                        new VisitCount(clinicId, clinicName, treatment, treatmentName, 1));
    }

    @Test
    void visit_counts_once_in_each_service_category_it_has_services_of() {
        // given
        visitWithServicesOf(clinicId, grooming, grooming, treatment);

        // when
        var response = requestVisitCounts(asFirstAdmin(), "2026-06-01", "2026-06-01");

        // then
        assertThat(countsOf(List.of(clinicId), response))
                .containsExactly(
                        new VisitCount(clinicId, clinicName, grooming, groomingName, 1),
                        new VisitCount(clinicId, clinicName, treatment, treatmentName, 1));
    }

    @Test
    void visit_without_services_counts_in_no_service_category() {
        // given
        visitWithServicesOf(clinicId, grooming);
        visitWithServicesOf(clinicId);

        // when
        var response = requestVisitCounts(asFirstAdmin(), "2026-06-01", "2026-06-01");

        // then
        assertThat(countsOf(List.of(clinicId), response))
                .containsExactly(
                        new VisitCount(clinicId, clinicName, grooming, groomingName, 1),
                        new VisitCount(clinicId, clinicName, null, null, 1));
    }

    @Test
    void service_removed_from_a_visit_counts_in_no_service_category() {
        // given
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        var groomedOnly = visitWithServicesOf(clinicId, grooming);
        removeAService(customerServiceStaff, groomedOnly, treatment);
        var nothingDone = visitWithServicesOf(clinicId);
        removeAService(customerServiceStaff, nothingDone, treatment);

        // when
        var response = requestVisitCounts(asFirstAdmin(), "2026-06-01", "2026-06-01");

        // then
        assertThat(countsOf(List.of(clinicId), response))
                .containsExactly(
                        new VisitCount(clinicId, clinicName, grooming, groomingName, 1),
                        new VisitCount(clinicId, clinicName, null, null, 1));
    }

    @Test
    void visits_of_each_clinic_are_counted_apart() {
        // given
        var anotherClinicName = uniqueClinicName();
        var anotherClinicId = createClinic(asFirstAdmin(), anotherClinicName).id();
        visitWithServicesOf(clinicId, grooming);
        visitWithServicesOf(anotherClinicId, grooming);

        // when
        var response = requestVisitCounts(asFirstAdmin(), "2026-06-01", "2026-06-01");

        // then
        assertThat(countsOf(List.of(clinicId, anotherClinicId), response))
                .containsExactlyInAnyOrder(
                        new VisitCount(clinicId, clinicName, grooming, groomingName, 1),
                        new VisitCount(anotherClinicId, anotherClinicName, grooming, groomingName, 1));
    }

    /** The dates are those in Vietnam, where a day starts at 17:00 of the day before in UTC. */
    @Test
    void visits_that_started_from_the_first_to_the_last_date_are_counted() {
        // given
        clock.set(Instant.parse("2026-06-01T16:59:59Z"));
        visitWithServicesOf(clinicId, grooming);
        clock.set(Instant.parse("2026-06-01T17:00:00Z"));
        visitWithServicesOf(clinicId, treatment);
        clock.set(Instant.parse("2026-06-02T17:00:00Z"));
        visitWithServicesOf(clinicId, grooming);

        // when
        var response = requestVisitCounts(asFirstAdmin(), "2026-06-02", "2026-06-02");

        // then
        assertThat(countsOf(List.of(clinicId), response))
                .containsExactly(new VisitCount(clinicId, clinicName, treatment, treatmentName, 1));
    }

    @Test
    void dates_in_the_wrong_order_are_refused() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = requestVisitCounts(admin, "2026-06-02", "2026-06-01");

        // then
        expectRefused(response, 400, "date-range-ends-before-start");
    }

    /** Starts a walk-in Visit at this Clinic with a new Service of each of these Service Categories. */
    private UUID visitWithServicesOf(UUID ofClinicId, UUID... serviceCategoryIds) {
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", ofClinicId);
        var visitId = startVisit(
                customerServiceStaff,
                ofClinicId,
                addPetOfNewCustomer(customerServiceStaff),
                createStaffMember("VETERINARIAN", ofClinicId).id());
        for (var serviceCategoryId : serviceCategoryIds) {
            var service = fixedPriceService(serviceCategoryId, uniqueServiceName(), 150_000);
            addService(
                    customerServiceStaff,
                    visitId,
                    createService(asFirstAdmin(), service).id());
        }
        return visitId;
    }

    /** Adds a new Service of this Service Category to an open Visit and removes it again. */
    private void removeAService(RestTestClient customerServiceStaff, UUID visitId, UUID serviceCategoryId) {
        var service = fixedPriceService(serviceCategoryId, uniqueServiceName(), 150_000);
        var performed = addService(
                customerServiceStaff,
                visitId,
                createService(asFirstAdmin(), service).id());
        removeService(customerServiceStaff, visitId, performed.id());
    }

    /**
     * The lines of these Clinics in the order of the report. Other tests share the database, so theirs are left out.
     */
    private static List<VisitCount> countsOf(List<UUID> clinicIds, ResponseSpec response) {
        return response
                .expectStatus()
                .isOk()
                .returnResult(new ParameterizedTypeReference<List<VisitCount>>() {})
                .getResponseBody()
                .stream()
                .filter(count -> clinicIds.contains(count.clinicId()))
                .toList();
    }

    /** One line of the report. */
    private record VisitCount(
            UUID clinicId,
            String clinicName,
            @Nullable UUID serviceCategoryId,
            @Nullable String serviceCategoryName,
            long visits) {}
}
