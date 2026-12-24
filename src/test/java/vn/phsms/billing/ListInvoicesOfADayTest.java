package vn.phsms.billing;

import static java.util.stream.Collectors.toMap;
import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.billing.BillingApi.CLINIC_INVOICES;
import static vn.phsms.billing.BillingApi.discount;
import static vn.phsms.billing.BillingApi.invoiceEdit;
import static vn.phsms.billing.BillingApi.line;
import static vn.phsms.billing.BillingApi.payInCash;
import static vn.phsms.billing.BillingApi.refund;
import static vn.phsms.billing.BillingApi.requestEditInvoice;
import static vn.phsms.billing.BillingApi.requestInvoiceOfVisit;
import static vn.phsms.billing.BillingApi.requestInvoicesOnDate;
import static vn.phsms.clinics.ClinicsApi.requestDeactivateClinic;
import static vn.phsms.reporting.ReportsApi.requestRevenue;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/** The Clinic of every test has an Unpaid Invoice from the start, which no list has until it is paid. */
class ListInvoicesOfADayTest extends WithUnpaidInvoice {

    @Test
    void list_has_the_invoices_paid_on_the_date_in_cash_and_by_bank_transfer_earliest_paid_first() {
        // given
        var inCash = paidInCash(clinicId, 150_000);
        clock.advance(Duration.ofMinutes(1));
        var byBankTransfer = paidByBankTransfer(clinicId, 200_000);
        clock.advance(Duration.ofMinutes(1));
        var lastInCash = paidInCash(clinicId, 70_000);

        // when
        var response = requestInvoicesOnDate(asStaffSignedInNow(), clinicId, "2026-06-01");

        // then
        expectRecords(response, inCash, byBankTransfer, lastInCash)
                .jsonPath("$[0].paymentMethod")
                .isEqualTo("CASH")
                .jsonPath("$[1].paymentMethod")
                .isEqualTo("BANK_TRANSFER");
    }

    @Test
    void invoices_paid_on_a_later_date_than_issued_are_on_that_date_in_the_order_they_were_paid() {
        // given
        var issuedFirst = unpaidInvoice(clinicId, 150_000);
        clock.advance(Duration.ofMinutes(1));
        var issuedLast = unpaidInvoice(clinicId, 200_000);
        clock.advance(Duration.ofDays(1));
        payInCash(asStaffSignedInNow(), issuedLast, 200_000);
        clock.advance(Duration.ofMinutes(1));
        payInCash(asStaffSignedInNow(), issuedFirst, 150_000);

        // when
        var issueDate = requestInvoicesOnDate(asStaffSignedInNow(), clinicId, "2026-06-01");
        var paymentDate = requestInvoicesOnDate(asStaffSignedInNow(), clinicId, "2026-06-02");

        // then
        expectRecords(issueDate);
        expectRecords(paymentDate, issuedLast, issuedFirst);
    }

    @Test
    void invoice_paid_on_one_date_and_refunded_on_another_is_on_both() {
        // given
        var inCash = paidInCash(clinicId, 150_000);
        clock.advance(Duration.ofMinutes(1));
        var byBankTransfer = paidByBankTransfer(clinicId, 200_000);
        clock.advance(Duration.ofDays(2));
        refund(asStaffSignedInNow(), byBankTransfer, "Medicine returned unopened", "CASH");
        clock.advance(Duration.ofMinutes(1));
        refund(asStaffSignedInNow(), inCash, "Charged twice", "BANK_TRANSFER");
        var paidOnRefundDate = paidInCash(clinicId, 70_000);

        // when
        var paymentDate = requestInvoicesOnDate(asStaffSignedInNow(), clinicId, "2026-06-01");
        var dateBetween = requestInvoicesOnDate(asStaffSignedInNow(), clinicId, "2026-06-02");
        var refundDate = requestInvoicesOnDate(asStaffSignedInNow(), clinicId, "2026-06-03");

        // then
        expectRecords(paymentDate, inCash, byBankTransfer);
        expectRecords(dateBetween);
        expectRecords(refundDate, inCash, byBankTransfer, paidOnRefundDate);
    }

    @Test
    void invoice_paid_and_refunded_on_the_same_date_is_listed_once() {
        // given
        var refunded = paidInCash(clinicId, 150_000);
        refund(asStaffSignedInNow(), refunded, "Medicine returned unopened", "CASH");

        // when
        var response = requestInvoicesOnDate(asStaffSignedInNow(), clinicId, "2026-06-01");

        // then
        expectRecords(response, refunded).jsonPath("$[0].state").isEqualTo("REFUNDED");
    }

    @Test
    void invoice_has_the_same_fields_as_the_invoice_of_its_visit() {
        // given
        requestEditInvoice(
                        customerServiceStaff,
                        invoice.id(),
                        invoiceEdit(
                                List.of(line(serviceLine, 1), line(medicineLine, 5)),
                                discount(10_000, "Long wait"),
                                invoice.version()))
                .expectStatus()
                .isOk();
        payInCash(customerServiceStaff, invoice.id(), 200_000);
        refund(customerServiceStaff, invoice.id(), "Medicine returned unopened", "BANK_TRANSFER");

        // when
        var response = requestInvoicesOnDate(customerServiceStaff, clinicId, "2026-06-01");

        // then
        var ofVisit = requestInvoiceOfVisit(customerServiceStaff, visitId)
                .expectStatus()
                .isOk()
                .returnResult(String.class)
                .getResponseBody();
        response.expectStatus().isOk().expectBody().json("[" + ofVisit + "]", JsonCompareMode.STRICT);
    }

    @Test
    void unpaid_invoice_is_on_no_date() {
        // given
        clock.advance(Duration.ofDays(1));
        var reader = asStaffSignedInNow();

        // when
        var issueDate = requestInvoicesOnDate(reader, clinicId, "2026-06-01");
        var today = requestInvoicesOnDate(reader, clinicId, "2026-06-02");

        // then
        expectRecords(issueDate);
        expectRecords(today);
    }

    /** The dates are those in Vietnam, where a day starts at 17:00 of the day before in UTC. */
    @Test
    void invoices_paid_just_before_and_just_after_midnight_are_on_different_dates() {
        // given
        clock.set(Instant.parse("2026-06-01T16:59:59.999999Z"));
        var beforeMidnight = paidInCash(clinicId, 150_000);
        clock.set(Instant.parse("2026-06-01T17:00:00Z"));
        var atMidnight = paidByBankTransfer(clinicId, 200_000);
        var reader = asStaffSignedInNow();

        // when
        var firstOfJune = requestInvoicesOnDate(reader, clinicId, "2026-06-01");
        var secondOfJune = requestInvoicesOnDate(reader, clinicId, "2026-06-02");

        // then
        expectRecords(firstOfJune, beforeMidnight);
        expectRecords(secondOfJune, atMidnight);
    }

    @Test
    void invoices_refunded_just_before_and_just_after_midnight_are_on_different_dates() {
        // given
        var refundedBeforeMidnight = paidInCash(clinicId, 150_000);
        var refundedAtMidnight = paidInCash(clinicId, 200_000);
        clock.set(Instant.parse("2026-06-02T16:59:59.999999Z"));
        refund(asStaffSignedInNow(), refundedBeforeMidnight, "Medicine returned unopened", "CASH");
        clock.set(Instant.parse("2026-06-02T17:00:00Z"));
        refund(asStaffSignedInNow(), refundedAtMidnight, "Medicine returned unopened", "CASH");
        var reader = asStaffSignedInNow();

        // when
        var secondOfJune = requestInvoicesOnDate(reader, clinicId, "2026-06-02");
        var thirdOfJune = requestInvoicesOnDate(reader, clinicId, "2026-06-03");

        // then
        expectRecords(secondOfJune, refundedBeforeMidnight);
        expectRecords(thirdOfJune, refundedAtMidnight);
    }

    @Test
    void totals_paid_less_totals_refunded_are_the_revenue_of_the_day_by_payment_method() {
        // given
        var paidTheDayBefore = paidByBankTransfer(clinicId, 200_000);
        clock.advance(Duration.ofDays(1));
        paidInCash(clinicId, 150_000);
        paidByBankTransfer(clinicId, 300_000);
        var refundedAtOnce = paidInCash(clinicId, 70_000);
        refund(asStaffSignedInNow(), refundedAtOnce, "Charged twice", "BANK_TRANSFER");
        refund(asStaffSignedInNow(), paidTheDayBefore, "Medicine returned unopened", "CASH");
        clock.advance(Duration.ofDays(1));
        refund(asStaffSignedInNow(), paidInCash(clinicId, 90_000), "Charged twice", "CASH");

        // when
        var response = requestInvoicesOnDate(asStaffSignedInNow(), clinicId, "2026-06-02");

        // then
        var reported = requestRevenue(asFirstAdmin(), "DAY", "2026-06-02", "2026-06-02");
        assertThat(paidLessRefundedOn(LocalDate.parse("2026-06-02"), response))
                .isEqualTo(Map.of("CASH", 150_000L, "BANK_TRANSFER", 100_000L))
                .isEqualTo(revenueOfTheClinic(reported));
    }

    @Test
    void date_without_paid_or_refunded_invoices_has_an_empty_list() {
        // given
        paidInCash(clinicId, 150_000);

        // when
        var response = requestInvoicesOnDate(customerServiceStaff, clinicId, "2026-05-31");

        // then
        response.expectStatus().isOk().expectBody().json("[]", JsonCompareMode.STRICT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "01/06/2026", "2026-06-31", "today"})
    void malformed_date_is_refused(String date) {
        // when
        var response = requestInvoicesOnDate(customerServiceStaff, clinicId, date);

        // then
        expectRefused(response, 400, "invalid-request");
    }

    @Test
    void missing_date_is_refused() {
        // when
        var response = customerServiceStaff.get().uri(CLINIC_INVOICES, clinicId).exchange();

        // then
        expectRefused(response, 400, "invalid-request");
    }

    @Test
    void admin_reads_the_invoices_of_every_clinic_as_its_customer_service_staff_do() {
        // given
        var ofClinic = paidInCash(clinicId, 150_000);
        var otherClinicId = createUniqueClinic();
        var ofOtherClinic = paidInCash(otherClinicId, 200_000);

        // when
        var response = requestInvoicesOnDate(asFirstAdmin(), clinicId, "2026-06-01");
        var otherResponse = requestInvoicesOnDate(asFirstAdmin(), otherClinicId, "2026-06-01");

        // then
        expectRecords(response, ofClinic);
        expectRecords(otherResponse, ofOtherClinic);
        expectSameRecords(
                requestInvoicesOnDate(asFirstAdmin(), clinicId, "2026-06-01"),
                requestInvoicesOnDate(customerServiceStaff, clinicId, "2026-06-01"));
    }

    @Test
    void list_has_no_invoices_refunded_at_another_clinic() {
        // given
        var otherClinicId = createUniqueClinic();
        var refundedAtOtherClinic = paidInCash(otherClinicId, 200_000);
        clock.advance(Duration.ofDays(1));
        refund(
                asNewStaffMember("CUSTOMER_SERVICE_STAFF", otherClinicId),
                refundedAtOtherClinic,
                "Medicine returned unopened",
                "CASH");

        // when
        var response = requestInvoicesOnDate(asFirstAdmin(), clinicId, "2026-06-02");
        var otherResponse = requestInvoicesOnDate(asFirstAdmin(), otherClinicId, "2026-06-02");

        // then
        expectRecords(response);
        expectRecords(otherResponse, refundedAtOtherClinic);
    }

    @Test
    void admin_reads_the_invoices_of_a_deactivated_clinic() {
        // given
        var paid = paidInCash(clinicId, 150_000);
        requestDeactivateClinic(asFirstAdmin(), clinicId).expectStatus().isOk();

        // when
        var response = requestInvoicesOnDate(asFirstAdmin(), clinicId, "2026-06-01");

        // then
        expectRecords(response, paid);
    }

    @Test
    void invoices_of_an_unknown_clinic_are_not_found_for_an_admin() {
        // given
        var unknownClinicId = UUID.randomUUID();

        // when
        var response = requestInvoicesOnDate(asFirstAdmin(), unknownClinicId, "2026-06-01");

        // then
        expectRefused(response, 404, "clinic-not-found");
    }

    @Test
    void customer_service_staff_cannot_read_the_invoices_of_another_clinic() {
        // given
        var staffOfAnotherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var response = requestInvoicesOnDate(staffOfAnotherClinic, clinicId, "2026-06-01");

        // then
        expectRefused(response, 403, "not-your-clinic");
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER"})
    void neither_veterinarians_nor_customers_read_the_invoices_of_a_clinic(String role) {
        // given
        var reader = role.equals("VETERINARIAN") ? asNewStaffMember(role, clinicId) : signedInAs(role);

        // when
        var response = requestInvoicesOnDate(reader, clinicId, "2026-06-01");

        // then
        expectForbidden(response);
    }

    /** Signs in a new staff member of the Clinic now: a client from before the clock moved may have expired. */
    private RestTestClient asStaffSignedInNow() {
        return asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
    }

    /** By Payment Method, what the listed Invoices paid on this date add up to, less those refunded on it. */
    private static Map<String, Long> paidLessRefundedOn(LocalDate date, ResponseSpec response) {
        var invoices = response.expectStatus()
                .isOk()
                .returnResult(new ParameterizedTypeReference<List<ListedInvoice>>() {})
                .getResponseBody();
        var totals = new HashMap<String, Long>();
        for (var listed : invoices) {
            if (isOn(date, listed.paidAt())) {
                totals.merge(listed.paymentMethod(), listed.total(), Long::sum);
            }
            if (listed.refund() != null && isOn(date, listed.refund().refundedAt())) {
                totals.merge(listed.paymentMethod(), -listed.total(), Long::sum);
            }
        }
        return totals;
    }

    private static boolean isOn(LocalDate date, Instant instant) {
        return instant.atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate().equals(date);
    }

    /** By Payment Method, what a report of one day says of the Clinic. Other tests share the database. */
    private Map<String, Long> revenueOfTheClinic(ResponseSpec report) {
        return report
                .expectStatus()
                .isOk()
                .returnResult(new ParameterizedTypeReference<List<Revenue>>() {})
                .getResponseBody()
                .stream()
                .filter(revenue -> revenue.clinicId().equals(clinicId))
                .collect(toMap(Revenue::paymentMethod, Revenue::revenue));
    }

    /** The parts of a listed Invoice that explain the Revenue. */
    private record ListedInvoice(
            long total,
            String paymentMethod,
            Instant paidAt,
            @Nullable ListedRefund refund) {}

    private record ListedRefund(Instant refundedAt) {}

    /** The parts of a line of the revenue report the tests need. */
    private record Revenue(UUID clinicId, String paymentMethod, long revenue) {}
}
