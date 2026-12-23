package vn.phsms.billing;

import static vn.phsms.billing.BillingApi.invoiceEdit;
import static vn.phsms.billing.BillingApi.line;
import static vn.phsms.billing.BillingApi.requestDeleteInvoice;
import static vn.phsms.billing.BillingApi.requestEditInvoice;
import static vn.phsms.billing.BillingApi.requestInvoiceOfVisit;
import static vn.phsms.billing.BillingApi.requestPayInCash;
import static vn.phsms.billing.BillingApi.requestPaymentLink;
import static vn.phsms.billing.BillingApi.requestRefund;

import java.util.List;
import java.util.Map;
import java.util.UUID;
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
        var responses = requestEverything(notCustomerServiceStaff, visitId, invoice.id());

        // then
        responses.forEach(response -> expectForbidden(response));
    }

    /** Sends each request Customer Service Staff may send about an Invoice. */
    private List<ResponseSpec> requestEverything(RestTestClient client, UUID ofVisit, UUID invoiceId) {
        return List.of(
                requestInvoiceOfVisit(client, ofVisit),
                requestEditInvoice(client, invoiceId, invoiceEdit(List.of(line(medicineLine, 4)), null, 0)),
                requestDeleteInvoice(client, invoiceId),
                requestPayInCash(client, invoiceId, 270_000),
                requestPaymentLink(client, invoiceId),
                requestRefund(client, invoiceId, Map.of("reason", "Medicine returned", "method", "CASH")));
    }
}
