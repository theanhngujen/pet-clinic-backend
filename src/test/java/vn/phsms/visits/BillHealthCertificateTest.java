package vn.phsms.visits;

import static java.util.Collections.nCopies;
import static java.util.stream.Collectors.joining;
import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.billing.BillingApi.awaitInvoiceOfVisit;
import static vn.phsms.catalog.CatalogApi.DEACTIVATE_SERVICE;
import static vn.phsms.catalog.CatalogApi.chooseServiceOfHealthCertificates;
import static vn.phsms.catalog.CatalogApi.createServiceRequiringAnesthesia;
import static vn.phsms.catalog.CatalogApi.requestDeactivate;
import static vn.phsms.visits.VisitsApi.addService;
import static vn.phsms.visits.VisitsApi.healthCertificate;
import static vn.phsms.visits.VisitsApi.issueHealthCertificate;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestCompleteVisit;
import static vn.phsms.visits.VisitsApi.requestIssueHealthCertificate;
import static vn.phsms.visits.VisitsApi.requestPetHealthCertificates;
import static vn.phsms.visits.VisitsApi.requestRecordWeight;
import static vn.phsms.visits.VisitsApi.requestRemoveService;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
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
        chooseServiceOfHealthCertificates(admin, createServicePricedByWeight(100_000, 150_000));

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

    @RepeatedTest(value = 5, failureThreshold = 1)
    void health_certificates_issued_while_the_weight_is_corrected_take_the_price_of_the_new_weight() throws Exception {
        // given
        chooseServiceOfHealthCertificates(admin, createServicePricedByWeight(100_000, 150_000));
        var requests = new ArrayList<Callable<String>>();
        requests.add(() -> codeOf(requestRecordWeight(customerServiceStaff, visitId, 4.35, 1)));
        Callable<String> issuing =
                () -> codeOf(requestIssueHealthCertificate(veterinarian, visitId, healthCertificate("2026-06-11")));
        requests.addAll(nCopies(4, issuing));

        // when
        var answers = atOnce(requests);

        // then
        assertThat(answers).containsOnly("accepted");
        servicesPerformed().expectBody().jsonPath("$[*].price").isEqualTo(List.of(100_000, 100_000, 100_000, 100_000));
    }

    /**
     * One that comes after the completion is refused, so an Invoice charges exactly those that were issued. With one
     * Visit alone, the last of them would often be saved before the Invoice is issued, and nothing would show.
     */
    @RepeatedTest(value = 5, failureThreshold = 1)
    void health_certificates_issued_while_visits_are_completed_are_on_their_invoices_or_refused() throws Exception {
        // given
        var visitIds = new HashMap<UUID, UUID>();
        for (var i = 0; i < 4; i++) {
            var otherPetId = addPetOfNewCustomer(customerServiceStaff);
            var id = startVisit(customerServiceStaff, clinicId, otherPetId, assigned.id());
            recordWeight(customerServiceStaff, id, 4.35);
            visitIds.put(otherPetId, id);
        }
        var completing = new ArrayList<Callable<String>>();
        var issuing = new ArrayList<Callable<String>>();
        for (var id : visitIds.values()) {
            completing.add(() -> codeOf(requestCompleteVisit(customerServiceStaff, id)));
            Callable<String> issuer = () -> Stream.generate(() ->
                            codeOf(requestIssueHealthCertificate(veterinarian, id, healthCertificate("2026-06-11"))))
                    .limit(4)
                    .distinct()
                    .collect(joining(", "));
            // Each issuer sends one request after another, so some are under way whenever the completion commits.
            issuing.addAll(nCopies(2, issuer));
        }

        // when
        var answers =
                atOnce(Stream.concat(completing.stream(), issuing.stream()).toList());

        // then
        assertThat(answers.subList(0, completing.size())).containsOnly("accepted");
        assertThat(answers.subList(completing.size(), answers.size()))
                .isSubsetOf("accepted", "accepted, visit-not-open", "visit-not-open");
        visitIds.forEach((otherPetId, id) -> assertThat(
                        awaitInvoiceOfVisit(customerServiceStaff, id).lines())
                .extracting(Line::id)
                .containsExactlyInAnyOrderElementsOf(servicesPerformedForHealthCertificatesOf(otherPetId)));
    }

    private List<UUID> servicesPerformedForHealthCertificatesOf(UUID otherPetId) {
        return requestPetHealthCertificates(customerServiceStaff, otherPetId)
                .expectStatus()
                .isOk()
                .returnResult(new ParameterizedTypeReference<List<HealthCertificate>>() {})
                .getResponseBody()
                .stream()
                .map(HealthCertificate::servicePerformedId)
                .toList();
    }
}
