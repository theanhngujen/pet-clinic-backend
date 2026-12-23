package vn.phsms.reporting.controller;

import java.time.LocalDate;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.reporting.dto.NextDueDateResponse;
import vn.phsms.reporting.dto.RevenueGrouping;
import vn.phsms.reporting.dto.RevenueResponse;
import vn.phsms.reporting.dto.VisitCountResponse;
import vn.phsms.reporting.service.ReportService;

/** What an Admin reads about the whole chain. Dates are local dates in Asia/Ho_Chi_Minh. */
@RestController
@RequestMapping("/api/v1/reports")
class ReportController {

    private final ReportService reports;

    ReportController(ReportService reports) {
        this.reports = reports;
    }

    /**
     * What every Clinic earned from one date to another, both included, by day or by month and by Payment Method. Each
     * Refund is taken off on the date it was recorded. A month at either end counts only its days in the range.
     */
    @GetMapping("/revenue")
    @PreAuthorize("hasRole('ADMIN')")
    List<RevenueResponse> revenue(
            @RequestParam RevenueGrouping groupBy, @RequestParam LocalDate from, @RequestParam LocalDate to) {
        return reports.revenue(groupBy, from, to);
    }

    /** How many Visits started at every Clinic from one date to another, both included, by Service Category. */
    @GetMapping("/visits")
    @PreAuthorize("hasRole('ADMIN')")
    List<VisitCountResponse> visits(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        return reports.visitCounts(from, to);
    }

    /** The active Pets of every Clinic that need their next dose from today to this date, earliest due first. */
    @GetMapping("/next-due-dates")
    @PreAuthorize("hasRole('ADMIN')")
    List<NextDueDateResponse> nextDueDates(@RequestParam LocalDate to) {
        return reports.nextDueDates(to);
    }
}
