package vn.phsms.billing;

import static vn.phsms.billing.BillingApi.awaitInvoiceOfVisit;
import static vn.phsms.billing.BillingApi.discount;
import static vn.phsms.billing.BillingApi.invoiceEdit;
import static vn.phsms.billing.BillingApi.line;
import static vn.phsms.billing.BillingApi.requestEditInvoice;
import static vn.phsms.billing.BillingApi.requestInvoiceOfVisit;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class EditUnpaidInvoiceTest extends WithUnpaidInvoice {

    @Test
    void customer_service_staff_correct_the_quantity_of_a_medicine() {
        // given
        var fewerUnits = invoiceEdit(List.of(line(serviceLine, 1), line(medicineLine, 4)), null, 0);

        // when
        var response = requestEditInvoice(customerServiceStaff, invoice.id(), fewerUnits);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.lines[1].quantity")
                .isEqualTo(4)
                .jsonPath("$.lines[1].amount")
                .isEqualTo(48_000)
                .jsonPath("$.total")
                .isEqualTo(198_000)
                .jsonPath("$.version")
                .isEqualTo(1);
        requestInvoiceOfVisit(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(198_000);
    }

    @Test
    void line_left_out_of_an_edit_is_charged_nothing_until_an_edit_brings_it_back() {
        // given
        var withoutService = invoiceEdit(List.of(line(medicineLine, 10)), null, 0);
        var withService = invoiceEdit(List.of(line(serviceLine, 1), line(medicineLine, 10)), null, 1);

        // when
        var takenOff = requestEditInvoice(customerServiceStaff, invoice.id(), withoutService);
        var broughtBack = requestEditInvoice(customerServiceStaff, invoice.id(), withService);

        // then
        takenOff.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.lines[0].id")
                .isEqualTo(serviceLine.toString())
                .jsonPath("$.lines[0].quantity")
                .isEqualTo(0)
                .jsonPath("$.total")
                .isEqualTo(120_000);
        broughtBack.expectStatus().isOk().expectBody().jsonPath("$.total").isEqualTo(270_000);
    }

    @Test
    void manual_discount_with_a_reason_lowers_the_total_until_an_edit_leaves_it_out() {
        // given
        var lines = List.of(line(serviceLine, 1), line(medicineLine, 10));
        var discounted = invoiceEdit(lines, discount(70_000, "Third Pet of this Customer"), 0);

        // when
        var response = requestEditInvoice(customerServiceStaff, invoice.id(), discounted);
        var withoutDiscount = requestEditInvoice(customerServiceStaff, invoice.id(), invoiceEdit(lines, null, 1));

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.subtotal")
                .isEqualTo(270_000)
                .jsonPath("$.manualDiscount.amount")
                .isEqualTo(70_000)
                .jsonPath("$.manualDiscount.reason")
                .isEqualTo("Third Pet of this Customer")
                .jsonPath("$.total")
                .isEqualTo(200_000);
        withoutDiscount
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.manualDiscount")
                .isEmpty()
                .jsonPath("$.total")
                .isEqualTo(270_000);
    }

    static Stream<Map<String, Object>> refusedDiscounts() {
        return Stream.of(
                Map.of("amount", 70_000),
                discount(70_000, " "),
                discount(70_000, "x".repeat(501)),
                Map.of("reason", "Regular Customer"),
                discount(0, "Regular Customer"),
                discount(9_007_199_254_740_992L, "Regular Customer"));
    }

    @ParameterizedTest
    @MethodSource("refusedDiscounts")
    void manual_discount_needs_a_reason_and_an_amount_that_is_positive_and_not_too_large(Map<String, Object> refused) {
        // given
        var edit = invoiceEdit(List.of(line(serviceLine, 1), line(medicineLine, 10)), refused, 0);

        // when
        var response = requestEditInvoice(customerServiceStaff, invoice.id(), edit);

        // then
        expectRefused(response, 400, "validation-failed");
        requestInvoiceOfVisit(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(270_000);
    }

    @Test
    void manual_discount_may_waive_the_whole_invoice_but_not_more() {
        // given
        var lines = List.of(line(serviceLine, 1), line(medicineLine, 10));

        // when
        var more = requestEditInvoice(
                customerServiceStaff, invoice.id(), invoiceEdit(lines, discount(270_001, "Goodwill"), 0));
        var whole = requestEditInvoice(
                customerServiceStaff, invoice.id(), invoiceEdit(lines, discount(270_000, "Goodwill"), 0));

        // then
        expectRefused(more, 409, "discount-exceeds-subtotal");
        whole.expectStatus().isOk().expectBody().jsonPath("$.total").isEqualTo(0);
    }

    @Test
    void manual_discount_may_waive_an_invoice_above_the_highest_single_price() {
        // given
        var expensive = awaitInvoiceOfVisit(customerServiceStaff, completeVisitCharging(1_000_000_000, 5_000, 1));
        var lines = expensive.lines().stream().map(line -> line(line.id(), 1)).toList();

        // when
        var response = requestEditInvoice(
                customerServiceStaff, expensive.id(), invoiceEdit(lines, discount(1_000_005_000, "Goodwill"), 0));

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.total").isEqualTo(0);
    }

    static Stream<Arguments> refusedLines() {
        return Stream.of(
                Arguments.of(Map.of("quantity", 1)),
                Arguments.of(Map.of("id", UUID.randomUUID())),
                Arguments.of(line(UUID.randomUUID(), 0)),
                Arguments.of(line(UUID.randomUUID(), 10_001)));
    }

    @ParameterizedTest
    @MethodSource("refusedLines")
    void line_of_an_edit_needs_an_id_and_a_quantity_from_one_to_ten_thousand(Map<String, Object> refused) {
        // given
        var edit = invoiceEdit(List.of(refused), null, 0);

        // when
        var response = requestEditInvoice(customerServiceStaff, invoice.id(), edit);

        // then
        expectRefused(response, 400, "validation-failed");
    }

    @Test
    void edit_adds_no_line_charges_no_line_twice_and_no_service_more_than_once() {
        // given
        var lineOfAnotherInvoice = awaitInvoiceOfVisit(customerServiceStaff, completeVisitCharging(90_000, 5_000, 1))
                .lines()
                .getFirst()
                .id();

        // when
        var added = requestEditInvoice(
                customerServiceStaff, invoice.id(), invoiceEdit(List.of(line(lineOfAnotherInvoice, 1)), null, 0));
        var twice = requestEditInvoice(
                customerServiceStaff,
                invoice.id(),
                invoiceEdit(List.of(line(medicineLine, 1), line(medicineLine, 2)), null, 0));
        var serviceTwice = requestEditInvoice(
                customerServiceStaff, invoice.id(), invoiceEdit(List.of(line(serviceLine, 2)), null, 0));

        // then
        expectRefused(added, 404, "invoice-line-not-found");
        expectRefused(twice, 400, "duplicate-invoice-line");
        expectRefused(serviceTwice, 400, "service-quantity-not-one");
    }

    @Test
    void edit_based_on_an_outdated_version_is_refused_even_when_the_total_stayed_the_same() {
        // given
        var other = awaitInvoiceOfVisit(customerServiceStaff, completeVisitCharging(24_000, 12_000, 2));
        var service = other.lines().get(0).id();
        var medicine = other.lines().get(1).id();
        var sameTotal = invoiceEdit(List.of(line(medicine, 4)), null, 0);
        var asIssued = invoiceEdit(List.of(line(service, 1), line(medicine, 2)), null, 0);

        // when
        var first = requestEditInvoice(customerServiceStaff, other.id(), sameTotal);
        var outdated = requestEditInvoice(customerServiceStaff, other.id(), asIssued);

        // then
        first.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(48_000)
                .jsonPath("$.version")
                .isEqualTo(1);
        expectRefused(outdated, 409, "concurrent-modification");
    }
}
