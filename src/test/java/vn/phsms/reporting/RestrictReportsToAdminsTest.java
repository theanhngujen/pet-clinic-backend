package vn.phsms.reporting;

import static vn.phsms.reporting.ReportsApi.requestNextDueDates;
import static vn.phsms.reporting.ReportsApi.requestRevenue;
import static vn.phsms.reporting.ReportsApi.requestVisitCounts;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.phsms.support.ApiTest;

class RestrictReportsToAdminsTest extends ApiTest {

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF", "CUSTOMER"})
    void only_admins_read_reports(String role) {
        // given
        var notAdmin = signedInAs(role);

        // when
        var revenue = requestRevenue(notAdmin, "DAY", "2026-06-01", "2026-06-30");
        var visitCounts = requestVisitCounts(notAdmin, "2026-06-01", "2026-06-30");
        var nextDueDates = requestNextDueDates(notAdmin, "2026-06-30");

        // then
        expectForbidden(revenue);
        expectForbidden(visitCounts);
        expectForbidden(nextDueDates);
    }
}
