package vn.phsms.visits;

import static java.util.stream.Collectors.joining;
import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.billing.BillingApi.awaitInvoiceOfVisit;
import static vn.phsms.catalog.CatalogApi.DEACTIVATE_SERVICE;
import static vn.phsms.catalog.CatalogApi.chooseServiceOfHealthCertificates;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.createServiceRequiringAnesthesia;
import static vn.phsms.catalog.CatalogApi.requestDeactivate;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.catalog.CatalogApi.weightTier;
import static vn.phsms.catalog.CatalogApi.weightTierFrom;
import static vn.phsms.catalog.CatalogApi.weightTieredService;
import static vn.phsms.visits.VisitsApi.addService;
import static vn.phsms.visits.VisitsApi.healthCertificate;
import static vn.phsms.visits.VisitsApi.issueHealthCertificate;
import static vn.phsms.visits.VisitsApi.requestCompleteVisit;
import static vn.phsms.visits.VisitsApi.requestIssueHealthCertificate;
import static vn.phsms.visits.VisitsApi.requestPetHealthCertificates;
import static vn.phsms.visits.VisitsApi.requestRemoveService;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.Stream;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.ParameterizedTypeReference;
import vn.phsms.billing.BillingApi.Line;
import vn.phsms.visits.VisitsApi.HealthCertificate;

class BillHealthCertificateTest extends WithVisitForHealthCertificate {

    @Test
    void health_certificate_adds_the_chosen_service_to_the_visit_at_its_current_price() {
        // when
        var issued = issueHealthCertificate(veterinarian, visitId, "2026-06-11");

        // then
        servicesPerformed()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(1)
                .jsonPath("$[0].id")
                .isEqualTo(issued.servicePerformedId().toString())
                .jsonPath("$[0].serviceId")
                .isEqualTo(serviceId.toString())
                .jsonPath("$[0].price")
                .isEqualTo(120_000)
                .jsonPath("$[0].addedByHand")
                .isEqualTo(false);
    }

    @Test
    void each_of_two_at_one_visit_names_the_service_performed_it_added() {
        // given
        var byHand = addService(customerServiceStaff, visitId, serviceId);
        clock.advance(Duration.ofMinutes(1));

        // when
        var first = issueHealthCertificate(veterinarian, visitId, "2026-06-11");
        clock.advance(Duration.ofMinutes(1));
        var second = issueHealthCertificate(veterinarian, visitId, "2026-06-12");

        // then
        expectRecords(servicesPerformed(), byHand.id(), first.servicePerformedId(), second.servicePerformedId());
    }

    @Test
    void health_certificate_is_refused_while_no_service_is_chosen() {
        // given
        chooseServiceOfHealthCertificates(admin, null);

        // when
        var response = requestIssueHealthCertificate(veterinarian, visitId, healthCertificate("2026-06-11"));

        // then
        expectRefused(response, 409, "health-certificate-service-not-chosen");
        expectNothingIssued();
    }

    @Test
    void health_certificate_is_refused_once_the_chosen_service_is_deactivated() {
        // given
        requestDeactivate(admin, DEACTIVATE_SERVICE, serviceId).expectStatus().isOk();

        // when
        var response = requestIssueHealthCertificate(veterinarian, visitId, healthCertificate("2026-06-11"));

        // then
        expectRefused(response, 409, "service-deactivated");
        expectNothingIssued();
    }

    @Test
    void health_certificate_billed_as_a_service_that_requires_anesthesia_needs_an_anesthesia_consent() {
        // given
        chooseServiceOfHealthCertificates(
                admin, createServiceRequiringAnesthesia(admin, createUniqueServiceCategory()));

        // when
        var response = requestIssueHealthCertificate(veterinarian, visitId, healthCertificate("2026-06-11"));

        // then
        expectRefused(response, 409, "anesthesia-consent-missing");
        expectNothingIssued();
    }

    @Test
    void health_certificate_billed_by_weight_tier_charges_the_price_for_the_weight_at_the_visit() {
        // given
        var pricedByWeight = weightTieredService(
                createUniqueServiceCategory(),
                uniqueServiceName(),
                List.of(weightTier("0", "10", 100_000), weightTierFrom("10", 150_000)));
        chooseServiceOfHealthCertificates(
                admin, createService(admin, pricedByWeight).id());

        // when
        issueHealthCertificate(veterinarian, visitId, "2026-06-11");

        // then
        servicesPerformed().expectBody().jsonPath("$[0].price").isEqualTo(150_000);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN"})
    void service_a_health_certificate_added_is_not_removed_from_the_visit(String role) {
        // given
        var issued = issueHealthCertificate(veterinarian, visitId, "2026-06-11");
        var staffMember = asNewStaffMember(role, clinicId);

        // when
        var response = requestRemoveService(staffMember, visitId, issued.servicePerformedId());

        // then
        expectRefused(response, 409, "service-not-added-by-hand");
        expectRecords(servicesPerformed(), issued.servicePerformedId());
    }

    /** One that comes after the completion is refused, so the Invoice charges exactly those that were issued. */
    @RepeatedTest(value = 5, failureThreshold = 1)
    void health_certificates_issued_while_the_visit_is_completed_are_on_its_invoice_or_refused() throws Exception {
        // given
        var requests = new ArrayList<Callable<String>>();
        requests.add(() -> codeOf(requestCompleteVisit(customerServiceStaff, visitId)));
        // Each issuer sends one request after another, so some are under way whenever the completion commits.
        for (var issuer = 0; issuer < 8; issuer++) {
            requests.add(() -> Stream.generate(() -> codeOf(
                            requestIssueHealthCertificate(veterinarian, visitId, healthCertificate("2026-06-11"))))
                    .limit(4)
                    .distinct()
                    .collect(joining(", ")));
        }

        // when
        var answers = atOnce(requests);

        // then
        assertThat(answers.getFirst()).isEqualTo("accepted");
        assertThat(answers.subList(1, answers.size()))
                .isSubsetOf("accepted", "accepted, visit-not-open", "visit-not-open");
        var issued = requestPetHealthCertificates(customerServiceStaff, petId)
                .returnResult(new ParameterizedTypeReference<List<HealthCertificate>>() {})
                .getResponseBody();
        assertThat(awaitInvoiceOfVisit(customerServiceStaff, visitId).lines())
                .extracting(Line::id)
                .containsExactlyInAnyOrderElementsOf(issued.stream()
                        .map(HealthCertificate::servicePerformedId)
                        .toList());
    }
}
