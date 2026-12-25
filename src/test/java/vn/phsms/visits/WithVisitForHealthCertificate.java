package vn.phsms.visits;

import static vn.phsms.catalog.CatalogApi.chooseServiceOfHealthCertificates;
import static vn.phsms.visits.VisitsApi.healthCertificate;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestIssueHealthCertificate;
import static vn.phsms.visits.VisitsApi.requestPetHealthCertificates;
import static vn.phsms.visits.VisitsApi.requestServicesPerformed;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/**
 * Every test starts with a weight of 12.5 kg recorded at the Visit, and Health Certificates billed as a Service of
 * 120,000 VND for the whole chain.
 */
abstract class WithVisitForHealthCertificate extends WithOpenVisit {

    /** What only staff and Admins read of a revocation. */
    protected static final Set<String> FIELDS_FOR_STAFF = Set.of("revocationReason", "revokedBy", "revokedByUsername");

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

    /** The records of this list with all their fields, failing the test if the request was refused. */
    protected static List<Map<String, Object>> records(ResponseSpec response) {
        return recordsWithout(Set.of(), response);
    }

    /** The records of this list without these fields, failing the test if the request was refused. */
    protected static List<Map<String, Object>> recordsWithout(Set<String> fields, ResponseSpec response) {
        var records = response.expectStatus()
                .isOk()
                .returnResult(new ParameterizedTypeReference<List<Map<String, Object>>>() {})
                .getResponseBody();
        records.forEach(found -> found.keySet().removeAll(fields));
        return records;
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
