package vn.phsms.visits;

import static vn.phsms.catalog.CatalogApi.chooseServiceOfMicrochipImplants;
import static vn.phsms.customers.MicrochipsApi.uniqueMicrochipNumber;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;

/** Every test starts with implants billed as a Service of 350,000 VND for the whole chain. */
abstract class WithVisitForImplant extends WithOpenVisit {

    protected final String number = uniqueMicrochipNumber();
    protected UUID serviceId;

    @BeforeEach
    void billImplants() {
        serviceId = createUniqueService(350_000);
        chooseServiceOfMicrochipImplants(admin, serviceId);
    }

    /** Fails the test unless the Pet has no Microchip on record and the Visit no Service. */
    protected void expectNothingRecorded() {
        pet().jsonPath("$.microchip").isEmpty();
        expectNoServicePerformed();
    }
}
