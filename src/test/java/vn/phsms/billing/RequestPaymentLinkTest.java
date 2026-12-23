package vn.phsms.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.billing.BillingApi.discount;
import static vn.phsms.billing.BillingApi.invoiceEdit;
import static vn.phsms.billing.BillingApi.line;
import static vn.phsms.billing.BillingApi.payInCash;
import static vn.phsms.billing.BillingApi.refund;
import static vn.phsms.billing.BillingApi.requestEditInvoice;
import static vn.phsms.billing.BillingApi.requestOwnPaymentLink;
import static vn.phsms.billing.BillingApi.requestPaymentLink;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RequestPaymentLinkTest extends WithUnpaidInvoice {

    @Test
    void customer_service_staff_get_a_qr_code_and_checkout_page_for_the_full_amount() {
        // given
        var unpaid = invoice.id();

        // when
        var response = requestPaymentLink(customerServiceStaff, unpaid);

        // then
        var link = payOs.onlyLink();
        assertThat(link.amount()).isEqualTo(270_000);
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.amount")
                .isEqualTo(270_000)
                .jsonPath("$.qrCode")
                .isEqualTo(link.qrCode())
                .jsonPath("$.checkoutUrl")
                .isEqualTo(link.checkoutUrl());
    }

    @Test
    void customer_gets_a_payment_link_for_their_own_invoice() {
        // given
        var unpaid = invoice.id();

        // when
        var response = requestOwnPaymentLink(customer, unpaid);

        // then
        var link = payOs.onlyLink();
        assertThat(link.amount()).isEqualTo(270_000);
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.checkoutUrl")
                .isEqualTo(link.checkoutUrl());
    }

    @Test
    void customer_gets_no_payment_link_for_an_invoice_of_another_customer() {
        // given
        var anotherCustomer = signedIn(signInCustomer(uniquePhoneNumber()));

        // when
        var response = requestOwnPaymentLink(anotherCustomer, invoice.id());
        var unknown = requestOwnPaymentLink(customer, UUID.randomUUID());

        // then
        expectRefused(response, 404, "invoice-not-found");
        expectRefused(unknown, 404, "invoice-not-found");
        assertThat(payOs.created()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void only_customers_request_payment_links_for_own_invoices(String role) {
        // given
        var notACustomer = signedInAs(role);

        // when
        var response = requestOwnPaymentLink(notACustomer, invoice.id());

        // then
        expectForbidden(response);
    }

    @Test
    void paid_or_refunded_invoice_gets_no_payment_link() {
        // given
        payInCash(customerServiceStaff, invoice.id(), 270_000);

        // when
        var whenPaid = requestPaymentLink(customerServiceStaff, invoice.id());
        refund(customerServiceStaff, invoice.id(), "Medicine returned unopened", "CASH");
        var whenRefunded = requestOwnPaymentLink(customer, invoice.id());

        // then
        expectRefused(whenPaid, 409, "invoice-already-paid");
        expectRefused(whenRefunded, 409, "invoice-already-paid");
        assertThat(payOs.created()).isEmpty();
    }

    @Test
    void invoice_with_nothing_to_pay_gets_no_payment_link() {
        // given
        var lines = List.of(line(serviceLine, 1), line(medicineLine, 10));
        var free = invoiceEdit(lines, discount(270_000, "Pet of a staff member"), 0);
        requestEditInvoice(customerServiceStaff, invoice.id(), free)
                .expectStatus()
                .isOk();

        // when
        var byStaff = requestPaymentLink(customerServiceStaff, invoice.id());
        var byCustomer = requestOwnPaymentLink(customer, invoice.id());

        // then
        expectRefused(byStaff, 409, "invoice-nothing-to-pay");
        expectRefused(byCustomer, 409, "invoice-nothing-to-pay");
        assertThat(payOs.created()).isEmpty();
    }
}
