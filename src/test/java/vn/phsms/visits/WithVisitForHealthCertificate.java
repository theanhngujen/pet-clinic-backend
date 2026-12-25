package vn.phsms.visits;

import static vn.phsms.catalog.CatalogApi.chooseServiceOfHealthCertificates;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestPetHealthCertificates;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;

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
        expectRecords(requestPetHealthCertificates(customerServiceStaff, petId));
        expectNoServicePerformed();
    }
}
