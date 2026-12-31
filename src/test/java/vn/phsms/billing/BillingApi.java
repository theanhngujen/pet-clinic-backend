package vn.phsms.billing;

import static org.awaitility.Awaitility.await;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.fakes.FakePayOs;

/** Requests to the Invoice endpoints that several tests share, also those of other modules. */
public final class BillingApi {

    static final String INVOICE_OF_VISIT = "/api/v1/visits/{id}/invoice";
    static final String INVOICE = "/api/v1/invoices/{id}";

    static final String CLINIC_INVOICES = "/api/v1/clinics/{id}/invoices";

    static final String OWN_INVOICES = "/api/v1/customers/me/invoices";

    private BillingApi() {}

    static ResponseSpec requestInvoiceOfVisit(RestTestClient staffMember, UUID visitId) {
        return staffMember.get().uri(INVOICE_OF_VISIT, visitId).exchange();
    }

    /** Reads the Invoices of a Clinic that were paid or refunded on this date. */
    public static ResponseSpec requestInvoicesOnDate(RestTestClient client, UUID clinicId, String date) {
        return client.get()
                .uri(CLINIC_INVOICES + "?date={date}", clinicId, date)
                .exchange();
    }

    /** Waits for the Invoice of a Visit that was just completed, failing the test if it is never issued. */
    public static Invoice awaitInvoiceOfVisit(RestTestClient customerServiceStaff, UUID visitId) {
        await().untilAsserted(() -> requestInvoiceOfVisit(customerServiceStaff, visitId)
                .expectStatus()
                .isOk());
        return requestInvoiceOfVisit(customerServiceStaff, visitId)
                .returnResult(Invoice.class)
                .getResponseBody();
    }

    /** A line of an edit, with the quantity to charge. */
    static Map<String, Object> line(UUID id, int quantity) {
        return Map.of("id", id, "quantity", quantity);
    }

    static Map<String, Object> discount(long amount, String reason) {
        return Map.of("amount", amount, "reason", reason);
    }

    /** The body of a request that edits an Invoice; it leaves out the Manual Discount when that is null. */
    static Map<String, Object> invoiceEdit(
            List<Map<String, Object>> lines, @Nullable Map<String, Object> manualDiscount, long version) {
        var edit = new HashMap<String, Object>(Map.of("lines", lines, "version", version));
        if (manualDiscount != null) {
            edit.put("manualDiscount", manualDiscount);
        }
        return edit;
    }

    static ResponseSpec requestEditInvoice(RestTestClient staffMember, UUID invoiceId, Map<String, Object> edit) {
        return staffMember
                .put()
                .uri(INVOICE, invoiceId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(edit)
                .exchange();
    }

    static ResponseSpec requestPayInCash(RestTestClient staffMember, UUID invoiceId, long amount) {
        return requestPayInCash(staffMember, invoiceId, Map.of("amount", amount));
    }

    static ResponseSpec requestPayInCash(RestTestClient staffMember, UUID invoiceId, Map<String, Object> payment) {
        return staffMember
                .post()
                .uri(INVOICE + "/cash-payments", invoiceId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(payment)
                .exchange();
    }

    /** Records the cash payment of an Unpaid Invoice, whose total this is, failing the test if it is refused. */
    public static void payInCash(RestTestClient customerServiceStaff, UUID invoiceId, long total) {
        requestPayInCash(customerServiceStaff, invoiceId, total).expectStatus().isCreated();
    }

    static ResponseSpec requestPaymentLink(RestTestClient staffMember, UUID invoiceId) {
        return staffMember.post().uri(INVOICE + "/payment-links", invoiceId).exchange();
    }

    static ResponseSpec requestOwnPaymentLink(RestTestClient customer, UUID invoiceId) {
        return customer.post()
                .uri(OWN_INVOICES + "/{id}/payment-links", invoiceId)
                .exchange();
    }

    /**
     * Requests a Payment Link of an Unpaid Invoice, failing the test if it is refused, and returns its checkout page.
     */
    static String checkoutUrlFor(RestTestClient customerServiceStaff, UUID invoiceId) {
        return requestPaymentLink(customerServiceStaff, invoiceId)
                .expectStatus()
                .isCreated()
                .returnResult(PaymentLink.class)
                .getResponseBody()
                .checkoutUrl();
    }

    /** Pays an Unpaid Invoice by a bank transfer that PayOS confirms, failing the test if it is refused. */
    public static void payByBankTransfer(
            RestTestClient customerServiceStaff, UUID invoiceId, RestTestClient api, FakePayOs payOs) {
        var checkoutUrl = checkoutUrlFor(customerServiceStaff, invoiceId);
        requestPayOsWebhook(api, payOs.confirmationOf(checkoutUrl))
                .expectStatus()
                .isNoContent();
    }

    /** The Invoice of this Visit as the API answers it, to compare with a later answer. */
    static String invoiceBodyOf(RestTestClient staffMember, UUID visitId) {
        return requestInvoiceOfVisit(staffMember, visitId)
                .expectStatus()
                .isOk()
                .returnResult(String.class)
                .getResponseBody();
    }

    /** Sends a webhook to the API as PayOS does, without signing in. */
    static ResponseSpec requestPayOsWebhook(RestTestClient api, Map<String, Object> webhook) {
        return api.post()
                .uri("/api/v1/payos-webhooks")
                .contentType(MediaType.APPLICATION_JSON)
                .body(webhook)
                .exchange();
    }

    static ResponseSpec requestRefund(RestTestClient staffMember, UUID invoiceId, Map<String, Object> refund) {
        return staffMember
                .post()
                .uri(INVOICE + "/refunds", invoiceId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(refund)
                .exchange();
    }

    /** Records the Refund of a Paid Invoice, failing the test if it is refused. */
    public static void refund(RestTestClient customerServiceStaff, UUID invoiceId, String reason, String method) {
        requestRefund(customerServiceStaff, invoiceId, Map.of("reason", reason, "method", method))
                .expectStatus()
                .isCreated();
    }

    static ResponseSpec requestDeleteInvoice(RestTestClient staffMember, UUID invoiceId) {
        return staffMember.delete().uri(INVOICE, invoiceId).exchange();
    }

    public static ResponseSpec requestOwnInvoices(RestTestClient customer) {
        return customer.get().uri(OWN_INVOICES).exchange();
    }

    /** The state of the Invoice a response carries, or the error code when the request was refused. */
    static String stateOrCodeOf(ResponseSpec response) {
        var answer = response.returnResult(StateOrCode.class).getResponseBody();
        return answer.code() == null ? answer.state() : answer.code();
    }

    /** The parts of an Invoice the tests need. */
    public record Invoice(UUID id, List<Line> lines, long version) {}

    /** Where a Payment Link is paid. */
    private record PaymentLink(String checkoutUrl) {}

    /** The id of a line of an Invoice. */
    public record Line(UUID id) {}

    /** The state of an Invoice, or the error code of a refusal. */
    private record StateOrCode(String state, String code) {}
}
