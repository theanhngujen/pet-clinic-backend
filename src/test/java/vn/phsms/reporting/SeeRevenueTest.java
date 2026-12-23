package vn.phsms.reporting;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.billing.BillingApi.awaitInvoiceOfVisit;
import static vn.phsms.billing.BillingApi.payByBankTransfer;
import static vn.phsms.billing.BillingApi.payInCash;
import static vn.phsms.billing.BillingApi.refund;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.fixedPriceService;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;
import static vn.phsms.reporting.ReportsApi.requestRevenue;
import static vn.phsms.visits.VisitsApi.addService;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;

/** Every test starts at 09:00 in Vietnam on Monday 1 June 2026 with a Clinic that has no Invoices. */
class SeeRevenueTest extends ApiTest {

    private static final Instant TUESDAY_2_JUNE = Instant.parse("2026-06-02T02:00:00Z");

    private String clinicName;
    private UUID clinicId;

    @BeforeEach
    void createClinicWithoutInvoices() {
        clinicName = uniqueClinicName();
        clinicId = createClinic(asFirstAdmin(), clinicName).id();
    }

    @Test
    void admin_sees_the_paid_invoices_of_each_day_split_by_payment_method() {
        // given
        paidInCash(clinicId, 150_000);
        paidInCash(clinicId, 100_000);
        paidByBankTransfer(clinicId, 200_000);
        unpaidInvoice(clinicId, 999_000);
        clock.set(TUESDAY_2_JUNE);
        paidInCash(clinicId, 70_000);

        // when
        var response = requestRevenue(asFirstAdmin(), "DAY", "2026-06-01", "2026-06-02");

        // then
        assertThat(revenueOf(List.of(clinicId), response))
                .containsExactly(
                        new Revenue(clinicId, clinicName, "2026-06-01", "BANK_TRANSFER", 200_000),
                        new Revenue(clinicId, clinicName, "2026-06-01", "CASH", 250_000),
                        new Revenue(clinicId, clinicName, "2026-06-02", "CASH", 70_000));
    }

    /** A day and a month end at midnight in Vietnam, which is 17:00 in UTC. */
    @Test
    void days_and_months_are_those_in_vietnam() {
        // given
        paidInCash(clinicId, 150_000);
        clock.set(Instant.parse("2026-06-30T16:59:59Z"));
        paidByBankTransfer(clinicId, 100_000);
        clock.set(Instant.parse("2026-06-30T17:00:00Z"));
        paidInCash(clinicId, 70_000);

        // when
        var byDay = requestRevenue(asFirstAdmin(), "DAY", "2026-06-01", "2026-07-31");
        var byMonth = requestRevenue(asFirstAdmin(), "MONTH", "2026-06-01", "2026-07-31");

        // then
        assertThat(revenueOf(List.of(clinicId), byDay))
                .containsExactly(
                        new Revenue(clinicId, clinicName, "2026-06-01", "CASH", 150_000),
                        new Revenue(clinicId, clinicName, "2026-06-30", "BANK_TRANSFER", 100_000),
                        new Revenue(clinicId, clinicName, "2026-07-01", "CASH", 70_000));
        assertThat(revenueOf(List.of(clinicId), byMonth))
                .containsExactly(
                        new Revenue(clinicId, clinicName, "2026-06-01", "BANK_TRANSFER", 100_000),
                        new Revenue(clinicId, clinicName, "2026-06-01", "CASH", 150_000),
                        new Revenue(clinicId, clinicName, "2026-07-01", "CASH", 70_000));
    }

    @Test
    void refund_is_taken_off_on_the_day_it_was_recorded_from_the_payment_method_of_its_invoice() {
        // given
        var refunded = paidByBankTransfer(clinicId, 150_000);
        paidByBankTransfer(clinicId, 100_000);
        clock.set(TUESDAY_2_JUNE);
        refund(asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId), refunded, "Medicine returned unopened", "CASH");

        // when
        var byDay = requestRevenue(asFirstAdmin(), "DAY", "2026-06-01", "2026-06-02");
        var byMonth = requestRevenue(asFirstAdmin(), "MONTH", "2026-06-01", "2026-06-30");

        // then
        assertThat(revenueOf(List.of(clinicId), byDay))
                .containsExactly(
                        new Revenue(clinicId, clinicName, "2026-06-01", "BANK_TRANSFER", 250_000),
                        new Revenue(clinicId, clinicName, "2026-06-02", "BANK_TRANSFER", -150_000));
        assertThat(revenueOf(List.of(clinicId), byMonth))
                .containsExactly(new Revenue(clinicId, clinicName, "2026-06-01", "BANK_TRANSFER", 100_000));
    }

    @Test
    void revenue_of_each_clinic_is_its_own() {
        // given
        var anotherClinicName = uniqueClinicName();
        var anotherClinicId = createClinic(asFirstAdmin(), anotherClinicName).id();
        paidInCash(clinicId, 150_000);
        paidInCash(anotherClinicId, 100_000);

        // when
        var response = requestRevenue(asFirstAdmin(), "DAY", "2026-06-01", "2026-06-01");

        // then
        assertThat(revenueOf(List.of(clinicId, anotherClinicId), response))
                .containsExactlyInAnyOrder(
                        new Revenue(clinicId, clinicName, "2026-06-01", "CASH", 150_000),
                        new Revenue(anotherClinicId, anotherClinicName, "2026-06-01", "CASH", 100_000));
    }

    @Test
    void only_payments_and_refunds_from_the_first_to_the_last_date_count() {
        // given
        paidInCash(clinicId, 150_000);
        clock.set(TUESDAY_2_JUNE);
        var refundedLater = paidInCash(clinicId, 70_000);
        clock.set(Instant.parse("2026-06-03T02:00:00Z"));
        refund(
                asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId),
                refundedLater,
                "Medicine returned unopened",
                "CASH");

        // when
        var response = requestRevenue(asFirstAdmin(), "MONTH", "2026-06-02", "2026-06-02");

        // then
        assertThat(revenueOf(List.of(clinicId), response))
                .containsExactly(new Revenue(clinicId, clinicName, "2026-06-01", "CASH", 70_000));
    }

    @Test
    void dates_in_the_wrong_order_are_refused() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = requestRevenue(admin, "DAY", "2026-06-02", "2026-06-01");

        // then
        expectRefused(response, 400, "date-range-ends-before-start");
    }

    /** Completes a walk-in Visit at this Clinic with one Service at this price and returns the id of its Invoice. */
    private UUID unpaidInvoice(UUID ofClinicId, long total) {
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", ofClinicId);
        var visitId = startVisit(
                customerServiceStaff,
                ofClinicId,
                addPetOfNewCustomer(customerServiceStaff),
                createStaffMember("VETERINARIAN", ofClinicId).id());
        var service = fixedPriceService(createUniqueServiceCategory(), uniqueServiceName(), total);
        addService(
                customerServiceStaff,
                visitId,
                createService(asFirstAdmin(), service).id());
        recordWeight(customerServiceStaff, visitId, 4.35);
        completeVisit(customerServiceStaff, visitId);
        return awaitInvoiceOfVisit(customerServiceStaff, visitId).id();
    }

    private UUID paidInCash(UUID ofClinicId, long total) {
        var invoiceId = unpaidInvoice(ofClinicId, total);
        payInCash(asNewStaffMember("CUSTOMER_SERVICE_STAFF", ofClinicId), invoiceId, total);
        return invoiceId;
    }

    private UUID paidByBankTransfer(UUID ofClinicId, long total) {
        var invoiceId = unpaidInvoice(ofClinicId, total);
        payByBankTransfer(asNewStaffMember("CUSTOMER_SERVICE_STAFF", ofClinicId), invoiceId, api, payOs);
        return invoiceId;
    }

    /**
     * The lines of these Clinics in the order of the report. Other tests share the database, so theirs are left out.
     */
    private static List<Revenue> revenueOf(List<UUID> clinicIds, ResponseSpec response) {
        return response
                .expectStatus()
                .isOk()
                .returnResult(new ParameterizedTypeReference<List<Revenue>>() {})
                .getResponseBody()
                .stream()
                .filter(revenue -> clinicIds.contains(revenue.clinicId()))
                .toList();
    }

    /** One line of the report. */
    private record Revenue(UUID clinicId, String clinicName, String startsOn, String paymentMethod, long revenue) {}
}
