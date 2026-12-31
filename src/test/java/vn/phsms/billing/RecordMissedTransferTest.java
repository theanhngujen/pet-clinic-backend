package vn.phsms.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static vn.phsms.billing.BillingApi.awaitInvoiceOfVisit;
import static vn.phsms.billing.BillingApi.checkoutUrlFor;
import static vn.phsms.billing.BillingApi.invoiceBodyOf;
import static vn.phsms.billing.BillingApi.payInCash;
import static vn.phsms.billing.BillingApi.requestInvoiceOfVisit;
import static vn.phsms.billing.BillingApi.requestOwnPaymentLink;
import static vn.phsms.billing.BillingApi.requestPayOsWebhook;
import static vn.phsms.billing.BillingApi.requestPaymentLink;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import vn.phsms.shared.DomainException;

/** What happens to a bank transfer that PayOS received but sent no webhook about. */
class RecordMissedTransferTest extends WithUnpaidInvoice {

    @Test
    void next_run_makes_the_invoice_paid_by_bank_transfer() {
        // given
        payOs.transferTo(checkoutUrlFor(customerServiceStaff, invoice.id()));
        clock.advance(Duration.ofMinutes(5));

        // when
        recordMissedTransfers();

        // then
        requestInvoiceOfVisit(customerServiceStaff, visitId).expectBody().json("""
                {"state": "PAID", "paymentMethod": "BANK_TRANSFER", "paidAt": "2026-06-01T02:05:00Z", "total": 270000}
                """);
    }

    @Test
    void request_of_staff_for_a_payment_link_makes_the_invoice_paid() {
        // given
        payOs.transferTo(checkoutUrlFor(customerServiceStaff, invoice.id()));
        clock.advance(Duration.ofMinutes(5));

        // when
        var response = requestPaymentLink(customerServiceStaff, invoice.id());

        // then
        expectRefused(response, 409, "invoice-already-paid");
        requestInvoiceOfVisit(customerServiceStaff, visitId).expectBody().json("""
                {"state": "PAID", "paymentMethod": "BANK_TRANSFER", "paidAt": "2026-06-01T02:05:00Z"}
                """);
        assertThat(payOs.created()).hasSize(1);
    }

    @Test
    void request_of_the_customer_for_a_payment_link_makes_the_invoice_paid() {
        // given
        payOs.transferTo(checkoutUrlFor(customerServiceStaff, invoice.id()));

        // when
        var response = requestOwnPaymentLink(customer, invoice.id());

        // then
        expectRefused(response, 409, "invoice-already-paid");
        expectInvoice("PAID", "BANK_TRANSFER");
    }

    @Test
    void transfers_that_add_up_to_the_total_make_the_invoice_paid() {
        // given
        var checkoutUrl = checkoutUrlFor(customerServiceStaff, invoice.id());
        payOs.transferTo(checkoutUrl, 200_000);
        payOs.transferTo(checkoutUrl, 70_000);

        // when
        recordMissedTransfers();

        // then
        expectInvoice("PAID", "BANK_TRANSFER");
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 269_999, 270_001})
    void transfer_of_another_sum_leaves_the_invoice_unpaid_and_is_named_when_a_link_is_requested(long received) {
        // given
        payOs.transferTo(checkoutUrlFor(customerServiceStaff, invoice.id()), received);

        // when
        recordMissedTransfers();
        var response = requestPaymentLink(customerServiceStaff, invoice.id());

        // then
        response.expectStatus()
                .isEqualTo(409)
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("bank-transfer-amount-differs")
                .jsonPath("$.detail")
                .isEqualTo("PayOS received " + received + " VND for the Invoice " + invoice.id()
                        + ", whose total is 270000 VND");
        expectInvoice("UNPAID", null);
        assertThat(payOs.created()).hasSize(1);
    }

    @Test
    void customer_is_told_of_a_transfer_of_another_sum() {
        // given
        payOs.transferTo(checkoutUrlFor(customerServiceStaff, invoice.id()), 100_000);

        // when
        var response = requestOwnPaymentLink(customer, invoice.id());

        // then
        expectRefused(response, 409, "bank-transfer-amount-differs");
        expectInvoice("UNPAID", null);
    }

    @Test
    void invoice_is_paid_in_cash_after_a_transfer_of_another_sum() {
        // given
        payOs.transferTo(checkoutUrlFor(customerServiceStaff, invoice.id()), 100_000);
        expectRefused(requestPaymentLink(customerServiceStaff, invoice.id()), 409, "bank-transfer-amount-differs");

        // when
        payInCash(customerServiceStaff, invoice.id(), 270_000);

        // then
        expectInvoice("PAID", "CASH");
    }

    @Test
    void saving_the_invoice_again_after_a_transfer_of_another_sum_allows_a_new_payment_link() {
        // given
        var underpaid = checkoutUrlFor(customerServiceStaff, invoice.id());
        payOs.transferTo(underpaid, 100_000);
        expectRefused(requestPaymentLink(customerServiceStaff, invoice.id()), 409, "bank-transfer-amount-differs");
        editTo(10);

        // when
        var replacement = checkoutUrlFor(customerServiceStaff, invoice.id());

        // then
        assertThat(replacement).isNotEqualTo(underpaid);
        assertThat(payOs.linkAt(replacement).amount()).isEqualTo(270_000);
    }

    @Test
    void webhook_that_arrives_after_the_run_has_no_effect() {
        // given
        var checkoutUrl = checkoutUrlFor(customerServiceStaff, invoice.id());
        payOs.transferTo(checkoutUrl);
        recordMissedTransfers();
        var paid = invoiceBodyOf(customerServiceStaff, visitId);
        clock.advance(Duration.ofMinutes(5));

        // when
        var response = requestPayOsWebhook(api, payOs.confirmationOf(checkoutUrl));

        // then
        response.expectStatus().isNoContent();
        assertThat(invoiceBodyOf(customerServiceStaff, visitId)).isEqualTo(paid).contains("BANK_TRANSFER");
    }

    @Test
    void run_asks_about_a_link_created_24_hours_ago() {
        // given
        clock.advance(Duration.ofMinutes(1));
        payOs.transferTo(checkoutUrlFor(customerServiceStaff, invoice.id()));
        clock.advance(Duration.ofHours(24));

        // when
        recordMissedTransfers();

        // then
        signInAgain();
        expectInvoice("PAID", "BANK_TRANSFER");
    }

    @Test
    void older_link_is_asked_about_only_when_a_payment_link_is_requested() {
        // given
        clock.advance(Duration.ofMinutes(1));
        payOs.transferTo(checkoutUrlFor(customerServiceStaff, invoice.id()));
        clock.advance(Duration.ofHours(24).plusSeconds(1));
        signInAgain();
        recordMissedTransfers();
        expectInvoice("UNPAID", null);

        // when
        var response = requestPaymentLink(customerServiceStaff, invoice.id());

        // then
        expectRefused(response, 409, "invoice-already-paid");
        expectInvoice("PAID", "BANK_TRANSFER");
    }

    @Test
    void transfer_is_recorded_by_a_later_run_when_payos_is_unavailable() {
        // given
        payOs.transferTo(checkoutUrlFor(customerServiceStaff, invoice.id()));
        payOs.fail();
        recordMissedTransfers();
        expectInvoice("UNPAID", null);
        payOs.recover();

        // when
        recordMissedTransfers();

        // then
        expectInvoice("PAID", "BANK_TRANSFER");
    }

    /** A run asks about the latest link first, so PayOS fails on one before that of this Invoice. */
    @Test
    void link_payos_does_not_answer_about_holds_up_no_other() {
        // given
        payOs.transferTo(checkoutUrlFor(customerServiceStaff, invoice.id()));
        clock.advance(Duration.ofMinutes(1));
        var later = awaitInvoiceOfVisit(customerServiceStaff, completeVisitCharging(150_000, 12_000, 10));
        checkoutUrlFor(customerServiceStaff, later.id());
        payOs.whileAnswering(() -> {
            throw new DomainException("payos-unavailable", HttpStatus.SERVICE_UNAVAILABLE, "Set by the test");
        });

        // when
        recordMissedTransfers();

        // then
        expectInvoice("PAID", "BANK_TRANSFER");
    }

    @Test
    void invoice_paid_in_cash_while_payos_answers_a_run_is_not_paid_again() {
        // given
        payOs.transferTo(checkoutUrlFor(customerServiceStaff, invoice.id()));
        payOs.whileAnswering(() -> payInCash(customerServiceStaff, invoice.id(), 270_000));

        // when
        recordMissedTransfers();

        // then
        expectInvoice("PAID", "CASH");
    }

    @Test
    void invoice_edited_while_payos_answers_a_run_stays_unpaid() {
        // given
        payOs.transferTo(checkoutUrlFor(customerServiceStaff, invoice.id()));
        payOs.whileAnswering(() -> editTo(4));

        // when
        recordMissedTransfers();

        // then
        expectInvoice("UNPAID", null);
    }

    @Test
    void invoice_edited_while_payos_answers_a_request_asks_for_another_request() {
        // given
        payOs.transferTo(checkoutUrlFor(customerServiceStaff, invoice.id()));
        payOs.whileAnswering(() -> editTo(4));

        // when
        var response = requestPaymentLink(customerServiceStaff, invoice.id());

        // then
        expectRefused(response, 409, "concurrent-modification");
        expectInvoice("UNPAID", null);
    }

    /** The money is what the Customer owes, though another link was opened by the time PayOS answered. */
    @Test
    void run_pays_an_unchanged_total_and_cancels_the_link_opened_while_payos_answered() {
        // given
        payOs.transferTo(checkoutUrlFor(customerServiceStaff, invoice.id()));
        payOs.whileAnswering(() -> {
            editTo(10);
            checkoutUrlFor(customerServiceStaff, invoice.id());
        });

        // when
        recordMissedTransfers();

        // then
        expectInvoice("PAID", "BANK_TRANSFER");
        assertThat(payOs.created()).hasSize(2);
        await().untilAsserted(() -> assertThat(payOs.open()).isEmpty());
    }

    private void recordMissedTransfers() {
        runJob("MissedTransferJob.recordMissed");
    }

    private void signInAgain() {
        customerServiceStaff =
                signedIn(signIn(customerServiceStaffMember.username(), customerServiceStaffMember.password()));
    }

    private void expectInvoice(String state, String paymentMethod) {
        requestInvoiceOfVisit(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$.state")
                .isEqualTo(state)
                .jsonPath("$.paymentMethod")
                .isEqualTo(paymentMethod);
    }
}
