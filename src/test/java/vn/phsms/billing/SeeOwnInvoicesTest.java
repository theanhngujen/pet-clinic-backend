package vn.phsms.billing;

import static vn.phsms.billing.BillingApi.awaitInvoiceOfVisit;
import static vn.phsms.billing.BillingApi.discount;
import static vn.phsms.billing.BillingApi.invoiceEdit;
import static vn.phsms.billing.BillingApi.line;
import static vn.phsms.billing.BillingApi.payInCash;
import static vn.phsms.billing.BillingApi.refund;
import static vn.phsms.billing.BillingApi.requestEditInvoice;
import static vn.phsms.billing.BillingApi.requestOwnInvoices;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;

class SeeOwnInvoicesTest extends WithUnpaidInvoice {

    @Test
    void customer_sees_their_invoices_with_payment_status_latest_first() {
        // given
        clock.advance(Duration.ofMinutes(1));
        var paid = awaitInvoiceOfVisit(customerServiceStaff, completeVisitCharging(90_000, 5_000, 2));
        payInCash(customerServiceStaff, paid.id(), 100_000);
        clock.advance(Duration.ofMinutes(1));
        var refunded = awaitInvoiceOfVisit(customerServiceStaff, completeVisitCharging(40_000, 5_000, 2));
        payInCash(customerServiceStaff, refunded.id(), 50_000);
        refund(customerServiceStaff, refunded.id(), "Medicine returned unopened", "BANK_TRANSFER");

        // when
        var response = requestOwnInvoices(customer);

        // then
        response.expectStatus().isOk().expectBody().json("""
                        [
                          {"id": "%s", "state": "REFUNDED", "total": 50000, "paymentMethod": "CASH",
                           "paidAt": "2026-06-01T02:02:00Z", "refundedAt": "2026-06-01T02:02:00Z"},
                          {"id": "%s", "state": "PAID", "total": 100000, "paymentMethod": "CASH",
                           "paidAt": "2026-06-01T02:01:00Z", "refundedAt": null},
                          {"id": "%s", "state": "UNPAID", "total": 270000, "paymentMethod": null,
                           "paidAt": null, "refundedAt": null, "petName": "Vàng", "visitId": "%s"}
                        ]
                        """.formatted(
                        refunded.id(), paid.id(), invoice.id(), visitId));
    }

    @Test
    void customer_sees_what_an_invoice_charges_and_its_discount_but_not_the_reason_staff_gave() {
        // given
        requestEditInvoice(
                        customerServiceStaff,
                        invoice.id(),
                        invoiceEdit(List.of(line(medicineLine, 5)), discount(10_000, "Complained at the desk"), 0))
                .expectStatus()
                .isOk();

        // when
        var response = requestOwnInvoices(customer);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[0].lines.length()")
                .isEqualTo(1)
                .jsonPath("$[0].lines[0].kind")
                .isEqualTo("MEDICINE")
                .jsonPath("$[0].lines[0].quantity")
                .isEqualTo(5)
                .jsonPath("$[0].lines[0].unitPrice")
                .isEqualTo(12_000)
                .jsonPath("$[0].lines[0].amount")
                .isEqualTo(60_000)
                .jsonPath("$[0].subtotal")
                .isEqualTo(60_000)
                .jsonPath("$[0].discountAmount")
                .isEqualTo(10_000)
                .jsonPath("$[0].total")
                .isEqualTo(50_000)
                .jsonPath("$[0].manualDiscount")
                .doesNotExist();
    }

    @Test
    void customer_sees_no_invoice_of_another_customer() {
        // given
        var anotherCustomer = signedIn(signInCustomer(uniquePhoneNumber()));

        // when
        var response = requestOwnInvoices(anotherCustomer);

        // then
        response.expectStatus().isOk().expectBody().json("[]", JsonCompareMode.STRICT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void only_customers_have_own_invoices(String role) {
        // given
        var notACustomer = signedInAs(role);

        // when
        var response = requestOwnInvoices(notACustomer);

        // then
        expectForbidden(response);
    }
}
