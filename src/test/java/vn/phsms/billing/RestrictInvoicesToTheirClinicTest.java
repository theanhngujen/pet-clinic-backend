package vn.phsms.billing;

import static vn.phsms.billing.BillingApi.invoiceEdit;
import static vn.phsms.billing.BillingApi.line;
import static vn.phsms.billing.BillingApi.requestDeleteInvoice;
import static vn.phsms.billing.BillingApi.requestEditInvoice;
import static vn.phsms.billing.BillingApi.requestInvoiceOfVisit;
import static vn.phsms.billing.BillingApi.requestPayInCash;
import static vn.phsms.billing.BillingApi.requestPaymentLink;
import static vn.phsms.billing.BillingApi.requestRefund;
import static vn.phsms.clinics.ClinicsApi.requestDeactivateClinic;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

class RestrictInvoicesToTheirClinicTest extends WithUnpaidInvoice {

    @Test
    void invoice_of_another_clinic_is_not_found() {
        // given
        var staffOfAnotherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var responses = requestEverything(staffOfAnotherClinic, visitId, invoice.id());

        // then
        responses.forEach(response -> expectRefused(response, 404, "invoice-not-found"));
        requestInvoiceOfVisit(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$.state")
                .isEqualTo("UNPAID")
                .jsonPath("$.total")
                .isEqualTo(270_000);
    }

    @Test
    void unknown_invoice_is_not_found() {
        // given
        var unknown = UUID.randomUUID();

        // when
        var responses = requestEverything(customerServiceStaff, unknown, unknown);

        // then
        responses.forEach(response -> expectRefused(response, 404, "invoice-not-found"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "VETERINARIAN", "CUSTOMER"})
    void only_customer_service_staff_settle_invoices(String role) {
        // given
        var notCustomerServiceStaff = role.equals("VETERINARIAN") ? asNewStaffMember(role, clinicId) : signedInAs(role);

        // when
        var responses = requestEveryChange(notCustomerServiceStaff, invoice.id());

        // then
        responses.forEach(response -> expectForbidden(response));
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER"})
    void neither_veterinarians_nor_customers_read_the_invoice_of_a_visit(String role) {
        // given
        var reader = role.equals("VETERINARIAN") ? asNewStaffMember(role, clinicId) : signedInAs(role);

        // when
        var response = requestInvoiceOfVisit(reader, visitId);

        // then
        expectForbidden(response);
    }

    @Test
    void admin_reads_the_invoices_of_every_clinic_as_its_customer_service_staff_do() {
        // given
        var firstVisitId = visitId;
        var firstStaffMember = customerServiceStaff;
        completeVisitWithServiceAndMedicine();

        // when
        var ofFirstClinic = requestInvoiceOfVisit(asFirstAdmin(), firstVisitId);
        var ofSecondClinic = requestInvoiceOfVisit(asFirstAdmin(), visitId);

        // then
        expectSameRecords(ofFirstClinic, requestInvoiceOfVisit(firstStaffMember, firstVisitId));
        expectSameRecords(ofSecondClinic, requestInvoiceOfVisit(customerServiceStaff, visitId));
    }

    @Test
    void admin_reads_the_invoice_of_a_visit_at_a_deactivated_clinic() {
        // given
        requestDeactivateClinic(asFirstAdmin(), clinicId).expectStatus().isOk();

        // when
        var response = requestInvoiceOfVisit(asFirstAdmin(), visitId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.id")
                .isEqualTo(invoice.id().toString());
    }

    @Test
    void admin_learns_whether_the_visit_or_only_its_invoice_is_missing() {
        // given
        var openVisitId = startVisit(customerServiceStaff, clinicId, petId, assignedVeterinarian.id());

        // when
        var ofOpenVisit = requestInvoiceOfVisit(asFirstAdmin(), openVisitId);
        var ofUnknownVisit = requestInvoiceOfVisit(asFirstAdmin(), UUID.randomUUID());

        // then
        expectRefused(ofOpenVisit, 404, "invoice-not-found");
        expectRefused(ofUnknownVisit, 404, "visit-not-found");
    }

    /** Sends each request Customer Service Staff may send about an Invoice. */
    private List<ResponseSpec> requestEverything(RestTestClient client, UUID ofVisit, UUID invoiceId) {
        return Stream.concat(
                        Stream.of(requestInvoiceOfVisit(client, ofVisit)),
                        requestEveryChange(client, invoiceId).stream())
                .toList();
    }

    /** Sends each request Customer Service Staff may send to settle an Invoice. */
    private List<ResponseSpec> requestEveryChange(RestTestClient client, UUID invoiceId) {
        return List.of(
                requestEditInvoice(client, invoiceId, invoiceEdit(List.of(line(medicineLine, 4)), null, 0)),
                requestDeleteInvoice(client, invoiceId),
                requestPayInCash(client, invoiceId, 270_000),
                requestPaymentLink(client, invoiceId),
                requestRefund(client, invoiceId, Map.of("reason", "Medicine returned", "method", "CASH")));
    }
}
