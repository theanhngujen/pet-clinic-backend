package vn.phsms.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.billing.BillingApi.payInCash;
import static vn.phsms.billing.BillingApi.refund;
import static vn.phsms.billing.BillingApi.requestInvoiceOfVisit;
import static vn.phsms.billing.BillingApi.requestRefund;
import static vn.phsms.billing.BillingApi.stateOrCodeOf;

import java.time.Duration;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class RefundInvoiceTest extends WithUnpaidInvoice {

    @ParameterizedTest
    @ValueSource(strings = {"CASH", "BANK_TRANSFER"})
    void refund_with_a_reason_and_method_makes_a_paid_invoice_refunded(String method) {
        // given
        payInCash(customerServiceStaff, invoice.id(), 270_000);
        clock.advance(Duration.ofMinutes(10));

        // when
        var response = requestRefund(
                customerServiceStaff, invoice.id(), Map.of("reason", "Medicine returned unopened", "method", method));

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.state")
                .isEqualTo("REFUNDED")
                .jsonPath("$.refund.reason")
                .isEqualTo("Medicine returned unopened")
                .jsonPath("$.refund.method")
                .isEqualTo(method)
                .jsonPath("$.refund.refundedAt")
                .isEqualTo("2026-06-01T02:10:00Z")
                .jsonPath("$.paymentMethod")
                .isEqualTo("CASH")
                .jsonPath("$.paidAt")
                .isEqualTo("2026-06-01T02:00:00Z");
        requestInvoiceOfVisit(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$.state")
                .isEqualTo("REFUNDED");
    }

    static Stream<Map<String, Object>> refusedRefunds() {
        return Stream.of(
                Map.of("method", "CASH"),
                Map.of("reason", " ", "method", "CASH"),
                Map.of("reason", "x".repeat(501), "method", "CASH"),
                Map.of("reason", "Medicine returned unopened"));
    }

    @ParameterizedTest
    @MethodSource("refusedRefunds")
    void refund_without_a_reason_or_method_is_refused(Map<String, Object> refused) {
        // given
        payInCash(customerServiceStaff, invoice.id(), 270_000);

        // when
        var response = requestRefund(customerServiceStaff, invoice.id(), refused);

        // then
        expectRefused(response, 400, "validation-failed");
        requestInvoiceOfVisit(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$.state")
                .isEqualTo("PAID")
                .jsonPath("$.refund")
                .isEmpty();
    }

    @Test
    void unpaid_invoice_cannot_be_refunded() {
        // given
        var unpaid = invoice.id();

        // when
        var response = requestRefund(
                customerServiceStaff, unpaid, Map.of("reason", "Medicine returned unopened", "method", "CASH"));

        // then
        expectRefused(response, 409, "invoice-not-paid");
    }

    @Test
    void refunded_invoice_cannot_be_refunded_again() {
        // given
        payInCash(customerServiceStaff, invoice.id(), 270_000);
        refund(customerServiceStaff, invoice.id(), "Medicine returned unopened", "CASH");

        // when
        var response = requestRefund(
                customerServiceStaff, invoice.id(), Map.of("reason", "Changed their mind", "method", "BANK_TRANSFER"));

        // then
        expectRefused(response, 409, "invoice-already-refunded");
    }

    @Test
    void of_refunds_recorded_at_once_only_one_is_kept() throws Exception {
        // given
        payInCash(customerServiceStaff, invoice.id(), 270_000);
        Callable<String> refunding = () -> stateOrCodeOf(requestRefund(
                customerServiceStaff, invoice.id(), Map.of("reason", "Medicine returned", "method", "CASH")));

        // when
        var answers = atOnce(Collections.nCopies(3, refunding));

        // then
        assertThat(answers)
                .containsExactlyInAnyOrder("REFUNDED", "invoice-already-refunded", "invoice-already-refunded");
    }
}
