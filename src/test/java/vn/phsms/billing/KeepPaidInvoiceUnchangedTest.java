package vn.phsms.billing;

import static vn.phsms.billing.BillingApi.invoiceEdit;
import static vn.phsms.billing.BillingApi.line;
import static vn.phsms.billing.BillingApi.payInCash;
import static vn.phsms.billing.BillingApi.refund;
import static vn.phsms.billing.BillingApi.requestDeleteInvoice;
import static vn.phsms.billing.BillingApi.requestEditInvoice;
import static vn.phsms.billing.BillingApi.requestInvoiceOfVisit;
import static vn.phsms.billing.BillingApi.requestPayInCash;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class KeepPaidInvoiceUnchangedTest extends WithUnpaidInvoice {

    @Test
    void paid_invoice_cannot_be_edited_or_deleted() {
        // given
        payInCash(customerServiceStaff, invoice.id(), 270_000);

        // when
        var edit = requestEditInvoice(
                customerServiceStaff, invoice.id(), invoiceEdit(List.of(line(medicineLine, 4)), null, 1));
        var deletion = requestDeleteInvoice(customerServiceStaff, invoice.id());

        // then
        expectRefused(edit, 409, "invoice-already-paid");
        expectRefused(deletion, 409, "invoice-already-paid");
        requestInvoiceOfVisit(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$.state")
                .isEqualTo("PAID")
                .jsonPath("$.total")
                .isEqualTo(270_000)
                .jsonPath("$.version")
                .isEqualTo(1);
    }

    @Test
    void refunded_invoice_cannot_be_edited_deleted_or_paid_again() {
        // given
        payInCash(customerServiceStaff, invoice.id(), 270_000);
        refund(customerServiceStaff, invoice.id(), "Medicine returned unopened", "CASH");

        // when
        var edit = requestEditInvoice(
                customerServiceStaff, invoice.id(), invoiceEdit(List.of(line(medicineLine, 4)), null, 2));
        var deletion = requestDeleteInvoice(customerServiceStaff, invoice.id());
        var payment = requestPayInCash(customerServiceStaff, invoice.id(), 270_000);

        // then
        expectRefused(edit, 409, "invoice-already-paid");
        expectRefused(deletion, 409, "invoice-already-paid");
        expectRefused(payment, 409, "invoice-already-paid");
    }

    @Test
    void unpaid_invoice_cannot_be_deleted_either_since_every_visit_keeps_its_invoice() {
        // given
        var unpaid = invoice.id();

        // when
        var response = requestDeleteInvoice(customerServiceStaff, unpaid);
        var unknown = requestDeleteInvoice(customerServiceStaff, UUID.randomUUID());

        // then
        expectRefused(response, 409, "invoice-not-deletable");
        expectRefused(unknown, 404, "invoice-not-found");
        requestInvoiceOfVisit(customerServiceStaff, visitId).expectStatus().isOk();
    }
}
