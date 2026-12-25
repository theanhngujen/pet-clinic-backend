package vn.phsms.visits;

import static vn.phsms.catalog.CatalogApi.chooseServiceOfMicrochipImplants;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;
import static vn.phsms.customers.MicrochipsApi.uniqueMicrochipNumber;
import static vn.phsms.customers.PetsApi.requestPet;
import static vn.phsms.visits.VisitsApi.requestServicesPerformed;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.BodyContentSpec;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;

/**
 * Every test starts at 09:01 in Vietnam on Monday 1 June 2026, with a walk-in Visit open since 09:00 of a dog without a
 * Microchip on record, and implants billed as a Service of 350,000 VND for the whole chain.
 */
abstract class WithVisitForImplant extends ApiTest {

    protected final String number = uniqueMicrochipNumber();
    protected final String clinicName = uniqueClinicName();
    protected RestTestClient admin;
    protected UUID clinicId;
    protected RestTestClient customerServiceStaff;
    protected NewStaffMember assigned;
    protected RestTestClient veterinarian;
    protected UUID petId;
    protected UUID visitId;
    protected UUID serviceId;

    @BeforeEach
    void startWalkInVisit() {
        admin = asFirstAdmin();
        clinicId = createClinic(admin, clinicName).id();
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        assigned = createStaffMember("VETERINARIAN", clinicId);
        veterinarian = signedIn(signIn(assigned.username(), assigned.password()));
        petId = addPetOfNewCustomer(customerServiceStaff);
        visitId = startVisit(customerServiceStaff, clinicId, petId, assigned.id());
        serviceId = createUniqueService(350_000);
        chooseServiceOfMicrochipImplants(admin, serviceId);
        // Later than the Visit started, so a test tells the two times apart.
        clock.advance(Duration.ofMinutes(1));
    }

    /** The Pet as staff read it, failing the test if they cannot. */
    protected BodyContentSpec pet() {
        return pet(customerServiceStaff);
    }

    /** The Pet as this staff member reads it, failing the test if they cannot. */
    protected BodyContentSpec pet(RestTestClient staffMember) {
        return requestPet(staffMember, petId).expectStatus().isOk().expectBody();
    }

    /** Fails the test unless the Pet has no Microchip on record and the Visit no Service. */
    protected void expectNothingRecorded() {
        pet().jsonPath("$.microchip").isEmpty();
        expectNoServicePerformed();
    }

    protected void expectNoServicePerformed() {
        servicesPerformed().expectBody().jsonPath("$").isEmpty();
    }

    /** The Services of the Visit as staff read them, failing the test if they cannot. */
    protected ResponseSpec servicesPerformed() {
        return requestServicesPerformed(customerServiceStaff, visitId)
                .expectStatus()
                .isOk();
    }
}
