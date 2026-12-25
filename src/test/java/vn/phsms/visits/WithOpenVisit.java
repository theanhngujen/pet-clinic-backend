package vn.phsms.visits;

import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.catalog.CatalogApi.weightTier;
import static vn.phsms.catalog.CatalogApi.weightTierFrom;
import static vn.phsms.catalog.CatalogApi.weightTieredService;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;
import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestPet;
import static vn.phsms.visits.VisitsApi.requestServicesPerformed;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.BodyContentSpec;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;

/**
 * Every test starts at 09:01 in Vietnam on Monday 1 June 2026, with a walk-in Visit open since 09:00 of the dog Vàng,
 * which has no Microchip on record. Its Customer has no Customer Account.
 */
abstract class WithOpenVisit extends ApiTest {

    protected final String clinicName = uniqueClinicName();
    protected final String customerPhoneNumber = uniquePhoneNumber();
    protected RestTestClient admin;
    protected UUID clinicId;
    protected long clinicVersion;
    protected RestTestClient customerServiceStaff;
    protected NewStaffMember assigned;
    protected RestTestClient veterinarian;
    protected UUID customerId;
    protected UUID petId;
    protected UUID visitId;

    @BeforeEach
    void startWalkInVisit() {
        admin = asFirstAdmin();
        var clinic = createClinic(admin, clinicName);
        clinicId = clinic.id();
        clinicVersion = clinic.version();
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        assigned = createStaffMember("VETERINARIAN", clinicId);
        veterinarian = signedIn(signIn(assigned.username(), assigned.password()));
        customerId = createCustomer(customerServiceStaff, "Nguyễn Thị Hoa", customerPhoneNumber);
        petId = addPetOfCustomer(customerServiceStaff, customerId, dog("Vàng"));
        visitId = startVisit(customerServiceStaff, clinicId, petId, assigned.id());
        // Later than the Visit started, so a test tells the two times apart.
        clock.advance(Duration.ofMinutes(1));
    }

    /** Creates a Service at the first price for a Pet lighter than 10 kg and at the second from there on. */
    protected UUID createServicePricedByWeight(long priceBelowTenKg, long priceFromTenKg) {
        var pricedByWeight = weightTieredService(
                createUniqueServiceCategory(),
                uniqueServiceName(),
                List.of(weightTier("0", "10", priceBelowTenKg), weightTierFrom("10", priceFromTenKg)));
        return createService(admin, pricedByWeight).id();
    }

    /** The Pet as staff read it, failing the test if they cannot. */
    protected BodyContentSpec pet() {
        return pet(customerServiceStaff);
    }

    /** The Pet as this staff member reads it, failing the test if they cannot. */
    protected BodyContentSpec pet(RestTestClient staffMember) {
        return requestPet(staffMember, petId).expectStatus().isOk().expectBody();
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
