package vn.phsms.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.billing.BillingApi.checkoutUrlFor;
import static vn.phsms.billing.BillingApi.invoiceBodyOf;
import static vn.phsms.billing.BillingApi.payInCash;
import static vn.phsms.billing.BillingApi.refund;
import static vn.phsms.billing.BillingApi.requestInvoiceOfVisit;
import static vn.phsms.billing.BillingApi.requestOwnInvoices;
import static vn.phsms.billing.BillingApi.requestPayInCash;
import static vn.phsms.billing.BillingApi.requestPayOsWebhook;
import static vn.phsms.billing.BillingApi.stateOrCodeOf;
import static vn.phsms.support.fakes.FakePayOs.transfer;
import static vn.phsms.support.fakes.FakePayOs.webhook;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ConfirmBankTransferTest extends WithUnpaidInvoice {

    @Test
    void confirmed_transfer_makes_the_invoice_paid_by_bank_transfer() {
        // given
        var checkoutUrl = checkoutUrlFor(customerServiceStaff, invoice.id());
        clock.advance(Duration.ofMinutes(5));

        // when
        var response = requestPayOsWebhook(api, payOs.confirmationOf(checkoutUrl));

        // then
        response.expectStatus().isNoContent();
        requestInvoiceOfVisit(customerServiceStaff, visitId).expectBody().json("""
                {"state": "PAID", "paymentMethod": "BANK_TRANSFER", "paidAt": "2026-06-01T02:05:00Z", "total": 270000}
                """);
        requestOwnInvoices(customer).expectBody().json("""
                [{"state": "PAID", "paymentMethod": "BANK_TRANSFER", "paidAt": "2026-06-01T02:05:00Z"}]
                """);
    }

    @Test
    void webhook_with_an_invalid_signature_is_refused_and_changes_nothing() {
        // given
        var orderCode = requestedOrderCode();
        var signedForAnotherAmount =
                payOs.signedWebhook(transfer(orderCode, 1)).get("signature").toString();

        // when
        var forged = requestPayOsWebhook(api, webhook(transfer(orderCode, 270_000), "0".repeat(64)));
        var tampered = requestPayOsWebhook(api, webhook(transfer(orderCode, 270_000), signedForAnotherAmount));

        // then
        expectRefused(forged, 400, "payos-signature-invalid");
        expectRefused(tampered, 400, "payos-signature-invalid");
        expectInvoiceIs("UNPAID");
    }

    @Test
    void webhook_without_data_or_signature_is_refused() {
        // given
        var orderCode = requestedOrderCode();

        // when
        var withoutSignature = requestPayOsWebhook(api, Map.of("data", transfer(orderCode, 270_000)));
        var withoutData = requestPayOsWebhook(api, Map.of("signature", "0".repeat(64)));

        // then
        expectRefused(withoutSignature, 400, "validation-failed");
        expectRefused(withoutData, 400, "validation-failed");
        expectInvoiceIs("UNPAID");
    }

    /** PayOS sends an example when the webhook is registered, and registers it only when the example is accepted. */
    @Test
    void example_webhook_of_the_payos_documentation_is_accepted_though_it_names_no_payment_link() {
        // given
        var signature = "412e915d2871504ed31be63c8f62a149a4410d34c4c42affc9006ef9917eaa03";
        var tampered = documentedTransfer();
        tampered.put("amount", 3001);

        // when
        var response = requestPayOsWebhook(api, webhook(documentedTransfer(), signature));
        var tamperedResponse = requestPayOsWebhook(api, webhook(tampered, signature));

        // then
        response.expectStatus().isNoContent();
        expectRefused(tamperedResponse, 400, "payos-signature-invalid");
    }

    @Test
    void repeated_webhook_has_no_effect() {
        // given
        var confirmation = payOs.confirmationOf(checkoutUrlFor(customerServiceStaff, invoice.id()));
        requestPayOsWebhook(api, confirmation).expectStatus().isNoContent();
        var paid = invoiceBodyOf(customerServiceStaff, visitId);
        clock.advance(Duration.ofMinutes(5));

        // when
        var response = requestPayOsWebhook(api, confirmation);

        // then
        response.expectStatus().isNoContent();
        assertThat(invoiceBodyOf(customerServiceStaff, visitId)).isEqualTo(paid).contains("BANK_TRANSFER");
    }

    @Test
    void webhook_after_a_cash_payment_has_no_effect() {
        // given
        var confirmation = payOs.confirmationOf(checkoutUrlFor(customerServiceStaff, invoice.id()));
        payInCash(customerServiceStaff, invoice.id(), 270_000);
        var paid = invoiceBodyOf(customerServiceStaff, visitId);

        // when
        var response = requestPayOsWebhook(api, confirmation);

        // then
        response.expectStatus().isNoContent();
        assertThat(invoiceBodyOf(customerServiceStaff, visitId)).isEqualTo(paid).contains("CASH");
    }

    @Test
    void webhook_after_a_refund_has_no_effect() {
        // given
        var confirmation = payOs.confirmationOf(checkoutUrlFor(customerServiceStaff, invoice.id()));
        requestPayOsWebhook(api, confirmation).expectStatus().isNoContent();
        refund(customerServiceStaff, invoice.id(), "Medicine returned unopened", "CASH");
        var refunded = invoiceBodyOf(customerServiceStaff, visitId);

        // when
        var response = requestPayOsWebhook(api, confirmation);

        // then
        response.expectStatus().isNoContent();
        assertThat(invoiceBodyOf(customerServiceStaff, visitId))
                .isEqualTo(refunded)
                .contains("REFUNDED");
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 269_999, 270_001})
    void transfer_of_another_amount_leaves_the_invoice_unpaid(long amount) {
        // given
        var orderCode = requestedOrderCode();

        // when
        var response = requestPayOsWebhook(api, payOs.signedWebhook(transfer(orderCode, amount)));

        // then
        response.expectStatus().isNoContent();
        expectInvoiceIs("UNPAID");
    }

    @Test
    void webhook_about_a_transfer_that_failed_leaves_the_invoice_unpaid() {
        // given
        var failed = transfer(requestedOrderCode(), 270_000);
        failed.put("code", "01");

        // when
        var response = requestPayOsWebhook(api, payOs.signedWebhook(failed));

        // then
        response.expectStatus().isNoContent();
        expectInvoiceIs("UNPAID");
    }

    @Test
    void field_that_payos_adds_later_is_part_of_what_it_signs() {
        // given
        var extended = transfer(requestedOrderCode(), 270_000);
        extended.put("addedLater", "anything");

        // when
        var response = requestPayOsWebhook(api, payOs.signedWebhook(extended));

        // then
        response.expectStatus().isNoContent();
        expectInvoiceIs("PAID");
    }

    @Test
    void transfer_and_cash_payment_recorded_at_once_pay_the_invoice_once() throws Exception {
        // given
        var confirmation = payOs.confirmationOf(checkoutUrlFor(customerServiceStaff, invoice.id()));
        Callable<String> confirming = () -> requestPayOsWebhook(api, confirmation)
                .returnResult(String.class)
                .getStatus()
                .toString();
        Callable<String> payingInCash =
                () -> stateOrCodeOf(requestPayInCash(customerServiceStaff, invoice.id(), 270_000));
        var requests = new ArrayList<>(Collections.nCopies(4, confirming));
        requests.add(payingInCash);

        // when
        var answers = atOnce(requests);

        // then
        assertThat(answers.subList(0, 4)).containsOnly("204 NO_CONTENT");
        assertThat(answers.getLast()).isIn("PAID", "invoice-already-paid");
        requestInvoiceOfVisit(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$.paymentMethod")
                .isEqualTo(answers.getLast().equals("PAID") ? "CASH" : "BANK_TRANSFER")
                .jsonPath("$.version")
                .isEqualTo(1);
    }

    /** Requests a Payment Link of the Invoice and returns its order code. */
    private long requestedOrderCode() {
        return payOs.linkAt(checkoutUrlFor(customerServiceStaff, invoice.id())).orderCode();
    }

    private void expectInvoiceIs(String state) {
        requestInvoiceOfVisit(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$.state")
                .isEqualTo(state);
    }

    /** From https://payos.vn/docs/tich-hop-webhook/kiem-tra-du-lieu-voi-signature/. */
    private static Map<String, Object> documentedTransfer() {
        var documented = new HashMap<String, Object>(Map.of(
                "orderCode", 123,
                "amount", 3000,
                "description", "VQRIO123",
                "accountNumber", "12345678",
                "reference", "TF230204212323",
                "transactionDateTime", "2023-02-04 18:25:00",
                "currency", "VND",
                "paymentLinkId", "124c33293c43417ab7879e14c8d9eb18",
                "code", "00",
                "desc", "Thành công"));
        for (var empty : List.of(
                "counterAccountBankId",
                "counterAccountBankName",
                "counterAccountName",
                "counterAccountNumber",
                "virtualAccountName",
                "virtualAccountNumber")) {
            documented.put(empty, "");
        }
        return documented;
    }
}
