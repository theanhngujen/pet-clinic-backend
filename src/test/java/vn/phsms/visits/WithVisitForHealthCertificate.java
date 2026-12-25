package vn.phsms.visits;

import static vn.phsms.catalog.CatalogApi.chooseServiceOfHealthCertificates;
import static vn.phsms.visits.VisitsApi.healthCertificate;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestIssueHealthCertificate;
import static vn.phsms.visits.VisitsApi.requestPetHealthCertificates;
import static vn.phsms.visits.VisitsApi.requestServicesPerformed;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.client.RestTestClient;

/**
 * Every test starts with a weight of 12.5 kg recorded at the Visit, and Health Certificates billed as a Service of
 * 120,000 VND for the whole chain.
 */
abstract class WithVisitForHealthCertificate extends WithOpenVisit {

    protected UUID serviceId;

    @BeforeEach
    void recordWeightAndBillHealthCertificates() {
        recordWeight(customerServiceStaff, visitId, 12.5);
        serviceId = createUniqueService(120_000);
        chooseServiceOfHealthCertificates(admin, serviceId);
    }

    /** Fails the test unless the Pet has no Health Certificate and the Visit no Service. */
    protected void expectNothingIssued() {
        expectNothingIssued(visitId);
    }

    /** Fails the test unless the Pet has no Health Certificate and this other Visit of it no Service. */
    protected void expectNothingIssued(UUID otherVisitId) {
        expectRecords(requestPetHealthCertificates(customerServiceStaff, petId));
        expectRecords(requestServicesPerformed(customerServiceStaff, otherVisitId));
    }

    /** Issues a Health Certificate and returns it as the API answers it, failing the test if it is refused. */
    protected static String issuedJson(RestTestClient issuer, UUID atVisitId) {
        return requestIssueHealthCertificate(issuer, atVisitId, healthCertificate("2026-06-11"))
                .expectStatus()
                .isCreated()
                .returnResult(String.class)
                .getResponseBody();
    }
}
