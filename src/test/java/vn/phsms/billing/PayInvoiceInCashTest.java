package vn.phsms.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.billing.BillingApi.awaitInvoiceOfVisit;
import static vn.phsms.billing.BillingApi.discount;
import static vn.phsms.billing.BillingApi.invoiceEdit;
import static vn.phsms.billing.BillingApi.line;
import static vn.phsms.billing.BillingApi.payInCash;
import static vn.phsms.billing.BillingApi.requestEditInvoice;
import static vn.phsms.billing.BillingApi.requestInvoiceOfVisit;
import static vn.phsms.billing.BillingApi.requestPayInCash;
import static vn.phsms.billing.BillingApi.stateOrCodeOf;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class PayInvoiceInCashTest extends WithUnpaidInvoice {

    @Test
    void cash_payment_of_the_full_amount_makes_the_invoice_paid() {
        // given
        clock.advance(Duration.ofMinutes(10));

        // when
        var response = requestPayInCash(customerServiceStaff, invoice.id(), 270_000);

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.state")
                .isEqualTo("PAID")
                .jsonPath("$.paymentMethod")
                .isEqualTo("CASH")
                .jsonPath("$.paidAt")
                .isEqualTo("2026-06-01T02:10:00Z")
                .jsonPath("$.total")
                .isEqualTo(270_000);
        requestInvoiceOfVisit(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$.state")
                .isEqualTo("PAID");
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 100_000, 269_999, 270_001})
    void cash_payment_of_another_amount_is_refused(long amount) {
        // given
        var unpaid = invoice.id();

        // when
        var response = requestPayInCash(customerServiceStaff, unpaid, amount);

        // then
        expectRefused(response, 409, "payment-not-full-amount");
        requestInvoiceOfVisit(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$.state")
                .isEqualTo("UNPAID")
                .jsonPath("$.paidAt")
                .isEmpty();
    }

    @Test
    void full_amount_is_what_remains_after_the_manual_discount() {
        // given
        var lines = List.of(line(serviceLine, 1), line(medicineLine, 10));
        requestEditInvoice(
                        customerServiceStaff,
                        invoice.id(),
                        invoiceEdit(lines, discount(70_000, "Third Pet of this Customer"), 0))
                .expectStatus()
                .isOk();

        // when
        var beforeDiscount = requestPayInCash(customerServiceStaff, invoice.id(), 270_000);
        var afterDiscount = requestPayInCash(customerServiceStaff, invoice.id(), 200_000);

        // then
        expectRefused(beforeDiscount, 409, "payment-not-full-amount");
        afterDiscount.expectStatus().isCreated();
    }

    @Test
    void invoice_above_the_highest_single_price_can_be_paid() {
        // given
        var expensive = awaitInvoiceOfVisit(customerServiceStaff, completeVisitCharging(1_000_000_000, 5_000, 1));

        // when
        var response = requestPayInCash(customerServiceStaff, expensive.id(), 1_000_005_000);

        // then
        response.expectStatus().isCreated();
    }

    static Stream<Map<String, Object>> refusedPayments() {
        return Stream.of(Map.of(), Map.of("amount", -1), Map.of("amount", 9_007_199_254_740_992L));
    }

    @ParameterizedTest
    @MethodSource("refusedPayments")
    void cash_payment_needs_an_amount_that_is_not_negative_or_too_large(Map<String, Object> refused) {
        // given
        var unpaid = invoice.id();

        // when
        var response = requestPayInCash(customerServiceStaff, unpaid, refused);

        // then
        expectRefused(response, 400, "validation-failed");
    }

    @Test
    void paid_invoice_cannot_be_paid_again() {
        // given
        payInCash(customerServiceStaff, invoice.id(), 270_000);

        // when
        var response = requestPayInCash(customerServiceStaff, invoice.id(), 270_000);

        // then
        expectRefused(response, 409, "invoice-already-paid");
    }

    @Test
    void of_cash_payments_recorded_at_once_only_one_pays_the_invoice() throws Exception {
        // given
        Callable<String> paying = () -> stateOrCodeOf(requestPayInCash(customerServiceStaff, invoice.id(), 270_000));

        // when
        var answers = atOnce(Collections.nCopies(5, paying));

        // then
        assertThat(answers)
                .containsExactlyInAnyOrder(
                        "PAID",
                        "invoice-already-paid",
                        "invoice-already-paid",
                        "invoice-already-paid",
                        "invoice-already-paid");
    }
}
