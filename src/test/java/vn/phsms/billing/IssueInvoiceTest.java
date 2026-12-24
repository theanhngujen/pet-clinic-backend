package vn.phsms.billing;

import static vn.phsms.billing.BillingApi.awaitInvoiceOfVisit;
import static vn.phsms.billing.BillingApi.requestInvoiceOfVisit;
import static vn.phsms.catalog.CatalogApi.createMedicine;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.fixedPriceService;
import static vn.phsms.catalog.CatalogApi.medicine;
import static vn.phsms.catalog.CatalogApi.uniqueMedicineName;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.visits.VisitsApi.addService;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.overridePrice;
import static vn.phsms.visits.VisitsApi.prescribe;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.removeService;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/**
 * Every test starts at 09:00 in Vietnam on Monday 1 June 2026, with an open walk-in Visit whose weight is recorded. The
 * Invoice follows the completion of its Visit shortly after, so the tests wait for it.
 */
class IssueInvoiceTest extends ApiTest {

    private RestTestClient admin;
    private UUID clinicId;
    private RestTestClient customerServiceStaff;
    private RestTestClient veterinarian;
    private UUID petId;
    private UUID visitId;

    @BeforeEach
    void startWalkInVisit() {
        admin = asFirstAdmin();
        clinicId = createUniqueClinic();
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        var assigned = createStaffMember("VETERINARIAN", clinicId);
        veterinarian = signedIn(signIn(assigned.username(), assigned.password()));
        petId = addPetOfNewCustomer(customerServiceStaff);
        visitId = startVisit(customerServiceStaff, clinicId, petId, assigned.id());
        recordWeight(customerServiceStaff, visitId, 4.35);
    }

    @Test
    void completed_visit_is_invoiced_for_its_services_and_medicines() {
        // given
        var category = createUniqueServiceCategory();
        var examination = uniqueServiceName();
        var nailTrim = uniqueServiceName();
        var antibiotic = uniqueMedicineName();
        addService(
                customerServiceStaff,
                visitId,
                createService(admin, fixedPriceService(category, examination, 150_000))
                        .id());
        clock.advance(Duration.ofMinutes(1));
        var trimmed = addService(
                customerServiceStaff,
                visitId,
                createService(admin, fixedPriceService(category, nailTrim, 80_000))
                        .id());
        overridePrice(veterinarian, visitId, trimmed, 50_000, "Only the front paws");
        prescribe(
                veterinarian,
                visitId,
                createMedicine(admin, medicine(antibiotic, 12_000)).id(),
                "1 tablet twice a day for 5 days",
                10);

        // when
        completeVisit(customerServiceStaff, visitId);

        // then
        awaitInvoiceOfVisit(customerServiceStaff, visitId);
        requestInvoiceOfVisit(customerServiceStaff, visitId).expectBody().json("""
                        {
                          "visitId": "%s",
                          "clinicId": "%s",
                          "customerName": "Nguyễn Thị Hoa",
                          "petId": "%s",
                          "petName": "Vàng",
                          "state": "UNPAID",
                          "lines": [
                            {"kind": "SERVICE", "name": "%s", "priceOverrideReason": null,
                             "quantity": 1, "unitPrice": 150000, "amount": 150000},
                            {"kind": "SERVICE", "name": "%s", "priceOverrideReason": "Only the front paws",
                             "quantity": 1, "unitPrice": 50000, "amount": 50000},
                            {"kind": "MEDICINE", "name": "%s", "priceOverrideReason": null,
                             "quantity": 10, "unitPrice": 12000, "amount": 120000}
                          ],
                          "subtotal": 320000,
                          "total": 320000,
                          "issuedAt": "2026-06-01T02:01:00Z"
                        }
                        """.formatted(
                        visitId, clinicId, petId, examination, nailTrim, antibiotic));
    }

    @Test
    void service_removed_from_the_visit_is_not_invoiced() {
        // given
        var category = createUniqueServiceCategory();
        var examination = uniqueServiceName();
        addService(
                customerServiceStaff,
                visitId,
                createService(admin, fixedPriceService(category, examination, 150_000))
                        .id());
        var notDone = addService(
                customerServiceStaff,
                visitId,
                createService(admin, fixedPriceService(category, uniqueServiceName(), 80_000))
                        .id());
        removeService(customerServiceStaff, visitId, notDone.id());

        // when
        completeVisit(customerServiceStaff, visitId);

        // then
        awaitInvoiceOfVisit(customerServiceStaff, visitId);
        requestInvoiceOfVisit(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$.lines.length()")
                .isEqualTo(1)
                .jsonPath("$.lines[0].name")
                .isEqualTo(examination)
                .jsonPath("$.total")
                .isEqualTo(150_000);
    }

    @Test
    void open_visit_has_no_invoice_yet() {
        // given
        var stillOpen = visitId;

        // when
        var response = requestInvoiceOfVisit(customerServiceStaff, stillOpen);

        // then
        expectRefused(response, 404, "invoice-not-found");
    }

    @Test
    void visit_without_services_or_medicines_is_invoiced_for_nothing() {
        // given
        var nothingDone = visitId;

        // when
        completeVisit(customerServiceStaff, nothingDone);

        // then
        awaitInvoiceOfVisit(customerServiceStaff, nothingDone);
        requestInvoiceOfVisit(customerServiceStaff, nothingDone)
                .expectBody()
                .jsonPath("$.lines")
                .isEmpty()
                .jsonPath("$.total")
                .isEqualTo(0);
    }
}
