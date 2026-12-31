package vn.phsms.billing;

import static vn.phsms.billing.BillingApi.awaitInvoiceOfVisit;
import static vn.phsms.billing.BillingApi.invoiceEdit;
import static vn.phsms.billing.BillingApi.line;
import static vn.phsms.billing.BillingApi.requestEditInvoice;
import static vn.phsms.catalog.CatalogApi.createMedicine;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.fixedPriceService;
import static vn.phsms.catalog.CatalogApi.medicine;
import static vn.phsms.catalog.CatalogApi.uniqueMedicineName;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.visits.VisitsApi.addService;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.prescribe;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.billing.BillingApi.Invoice;
import vn.phsms.support.ApiTest;

/**
 * Base for tests that start at 09:00 in Vietnam on Monday 1 June 2026 with the Unpaid Invoice of a completed Visit: one
 * Service at 150,000 VND and 10 units of a Medicine at 12,000 VND, 270,000 VND in all, at version 0. The Pet's Customer
 * is signed in to the app.
 */
abstract class WithUnpaidInvoice extends ApiTest {

    protected UUID clinicId;
    protected NewStaffMember customerServiceStaffMember;
    protected RestTestClient customerServiceStaff;
    protected NewStaffMember assignedVeterinarian;
    protected RestTestClient customer;
    protected UUID petId;
    protected UUID visitId;
    protected Invoice invoice;
    protected UUID serviceLine;
    protected UUID medicineLine;

    @BeforeEach
    void completeVisitWithServiceAndMedicine() {
        clinicId = createUniqueClinic();
        customerServiceStaffMember = createStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        customerServiceStaff =
                signedIn(signIn(customerServiceStaffMember.username(), customerServiceStaffMember.password()));
        assignedVeterinarian = createStaffMember("VETERINARIAN", clinicId);
        customer = signedIn(signInCustomer(uniquePhoneNumber()));
        petId = addOwnPet(customer, dog("Vàng"));
        visitId = completeVisitCharging(150_000, 12_000, 10);
        invoice = awaitInvoiceOfVisit(customerServiceStaff, visitId);
        serviceLine = invoice.lines().get(0).id();
        medicineLine = invoice.lines().get(1).id();
    }

    /**
     * Edits the Invoice, at version 0, to this many units of the Medicine: 4 lower its total to 198,000 VND, and 10
     * leave it as it is.
     */
    protected void editTo(int medicineUnits) {
        var edit = invoiceEdit(List.of(line(serviceLine, 1), line(medicineLine, medicineUnits)), null, 0);
        requestEditInvoice(customerServiceStaff, invoice.id(), edit)
                .expectStatus()
                .isOk();
    }

    /** Completes a walk-in Visit of the Pet with one new Service and one new Medicine, and returns its id. */
    protected UUID completeVisitCharging(long servicePrice, long medicineUnitPrice, int medicineQuantity) {
        var admin = asFirstAdmin();
        var veterinarian = signedIn(signIn(assignedVeterinarian.username(), assignedVeterinarian.password()));
        var charged = startVisit(customerServiceStaff, clinicId, petId, assignedVeterinarian.id());
        var service = fixedPriceService(createUniqueServiceCategory(), uniqueServiceName(), servicePrice);
        addService(customerServiceStaff, charged, createService(admin, service).id());
        prescribe(
                veterinarian,
                charged,
                createMedicine(admin, medicine(uniqueMedicineName(), medicineUnitPrice))
                        .id(),
                "1 tablet twice a day",
                medicineQuantity);
        recordWeight(customerServiceStaff, charged, 4.35);
        completeVisit(customerServiceStaff, charged);
        return charged;
    }
}
