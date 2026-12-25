package vn.phsms.reporting.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.simple.JdbcClient.StatementSpec;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.reporting.dto.NextDueDateResponse;
import vn.phsms.reporting.dto.RevenueGrouping;
import vn.phsms.reporting.dto.RevenueResponse;
import vn.phsms.reporting.dto.VisitCountResponse;
import vn.phsms.shared.ClinicTime;
import vn.phsms.shared.DomainException;

/**
 * The Admin reports: SQL that reads the schemas of other modules, under the report role (ADR 0004). A range of dates
 * includes its first and its last one, and is refused with date-range-ends-before-start when they are the wrong way
 * round.
 */
@Service
@Transactional(readOnly = true)
public class ReportService {

    private final JdbcClient jdbc;
    private final Clock clock;

    ReportService(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock.withZone(ClinicTime.ZONE);
    }

    /**
     * What every Clinic earned in these dates by day or month and by Payment Method, earliest first; a day or month
     * without payments and Refunds is left out. A Refund is taken off when it was recorded, not when its Invoice was
     * paid, so the revenue of a past day never changes, and from the Payment Method the Invoice was paid with.
     */
    public List<RevenueResponse> revenue(RevenueGrouping groupBy, LocalDate from, LocalDate to) {
        requireInOrder(from, to);
        return asReportRole("""
                with payment_or_refund as (
                    select clinic_id, payment_method, paid_at as recorded_at, total as amount
                    from billing.invoice
                    where paid_at >= :start and paid_at < :end
                    union all
                    select clinic_id, payment_method, refunded_at, -total
                    from billing.invoice
                    where refunded_at >= :start and refunded_at < :end
                )
                select clinic.id as clinic_id, clinic.name as clinic_name,
                       date_trunc(:unit, payment_or_refund.recorded_at at time zone :zone)::date as starts_on,
                       payment_or_refund.payment_method, sum(payment_or_refund.amount)::bigint as revenue
                from payment_or_refund
                join clinics.clinic on clinic.id = payment_or_refund.clinic_id
                group by clinic.id, clinic.name, starts_on, payment_or_refund.payment_method
                order by starts_on, clinic_name, clinic_id, payment_method
                """)
                .param("unit", groupBy.name())
                .param("zone", ClinicTime.ZONE.getId())
                .param("start", startOf(from))
                .param("end", startOf(to.plusDays(1)))
                .query(RevenueResponse.class)
                .list();
    }

    /**
     * How many Visits, open or completed, started at every Clinic in these dates, by the Service Categories of their
     * Services performed: a walk-in has no other. One removed from its Visit does not count. A Service counts in the
     * category it has now, also for past Visits. Visits without a Service come last for their Clinic.
     */
    public List<VisitCountResponse> visitCounts(LocalDate from, LocalDate to) {
        requireInOrder(from, to);
        return asReportRole("""
                select clinic.id as clinic_id, clinic.name as clinic_name,
                       category.id as service_category_id, category.name as service_category_name,
                       count(distinct visit.id) as visits
                from visits.visit
                join clinics.clinic on clinic.id = visit.clinic_id
                left join visits.service_performed performed
                  on performed.visit_id = visit.id and performed.removed_at is null
                left join catalog.service on service.id = performed.service_id
                left join catalog.service_category category on category.id = service.service_category_id
                where visit.started_at >= :start and visit.started_at < :end
                group by clinic.id, clinic.name, category.id, category.name
                order by clinic_name, clinic_id, service_category_name nulls last, service_category_id
                """)
                .param("start", startOf(from))
                .param("end", startOf(to.plusDays(1)))
                .query(VisitCountResponse.class)
                .list();
    }

    /**
     * The Next Due Dates of active Pets at every Clinic from today to this date, earliest first. Superseded ones are
     * left out by the same rule as in the Vaccination Record: a later Vaccination of the same Vaccine, by its instant
     * and then its id, even when its own Next Due Date is after {@code to}.
     */
    public List<NextDueDateResponse> nextDueDates(LocalDate to) {
        var today = LocalDate.now(clock);
        requireInOrder(today, to);
        return asReportRole("""
                select vaccination.next_due_date, vaccination.vaccine_id, vaccination.vaccine_name,
                       pet.id as pet_id, pet.name as pet_name,
                       customer.id as customer_id, customer.name as customer_name, customer.phone_number,
                       clinic.id as clinic_id, clinic.name as clinic_name
                from visits.vaccination
                join visits.visit on visit.id = vaccination.visit_id
                join clinics.clinic on clinic.id = visit.clinic_id
                join customers.pet on pet.id = vaccination.pet_id
                join customers.customer on customer.id = pet.customer_id
                where vaccination.next_due_date between :today and :to
                  and pet.status = 'ACTIVE'
                  and not exists (
                    select from visits.vaccination later
                    where later.pet_id = vaccination.pet_id
                      and later.vaccine_id = vaccination.vaccine_id
                      and (later.vaccinated_at, later.id) > (vaccination.vaccinated_at, vaccination.id))
                order by vaccination.next_due_date, vaccination.id
                """)
                .param("today", today)
                .param("to", to)
                .query(NextDueDateResponse.class)
                .list();
    }

    private static void requireInOrder(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new DomainException(
                    "date-range-ends-before-start",
                    HttpStatus.BAD_REQUEST,
                    "The report starts on " + from + " and cannot end on " + to);
        }
    }

    /** The first instant of this date at the Clinics, as a type the JDBC driver takes. */
    private static OffsetDateTime startOf(LocalDate date) {
        return ClinicTime.startOf(date).atOffset(ZoneOffset.UTC);
    }

    /**
     * This query under the report role, which only reads. The connection gets the application role back when the
     * transaction ends.
     */
    private StatementSpec asReportRole(String sql) {
        jdbc.sql("set local role phsms_report").update();
        return jdbc.sql(sql);
    }
}
