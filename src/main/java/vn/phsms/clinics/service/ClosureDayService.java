package vn.phsms.clinics.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.clinics.entity.ClosureDay;
import vn.phsms.clinics.repository.ClosureDayRepository;
import vn.phsms.shared.DomainException;

@Service
public class ClosureDayService {

    private static final Logger log = LoggerFactory.getLogger(ClosureDayService.class);
    private static final String DUPLICATE_CLOSURE_DAY = "duplicate-closure-day";
    /** The unique constraint on {@code clinics.closure_day (clinic_id, date)}. */
    private static final String CLINIC_DATE_CONSTRAINT = "closure_day_clinic_id_date_key";

    private final ClinicService clinics;
    private final ClosureDayRepository closureDays;
    private final Clock clock;

    ClosureDayService(ClinicService clinics, ClosureDayRepository closureDays, Clock clock) {
        this.clinics = clinics;
        this.closureDays = closureDays;
        this.clock = clock;
    }

    /**
     * Makes this date a Closure Day of the Clinic. Fails with clinic-not-found when there is no such Clinic, and with
     * duplicate-closure-day when the date already is one.
     */
    @Transactional
    public ClosureDay add(UUID clinicId, LocalDate date) {
        var clinic = clinics.get(clinicId);
        if (closureDays.existsByClinicIdAndDate(clinicId, date)) {
            throw duplicateClosureDay(null);
        }
        ClosureDay closureDay;
        try {
            closureDay = closureDays.saveAndFlush(ClosureDay.create(clinic, date, clock.instant()));
        } catch (DataIntegrityViolationException e) {
            if (e.getCause() instanceof ConstraintViolationException violation
                    && CLINIC_DATE_CONSTRAINT.equals(violation.getConstraintName())) {
                // Another request added the same date between the check and the insert.
                throw duplicateClosureDay(e);
            }
            throw e;
        }
        log.info("Added Closure Day {} to Clinic {}", date, clinicId);
        return closureDay;
    }

    /** The date is left out of the message, as for every value a constraint violation quotes. */
    private static DomainException duplicateClosureDay(@Nullable Exception cause) {
        var message = "The date already is a Closure Day of the Clinic";
        return cause == null
                ? new DomainException(DUPLICATE_CLOSURE_DAY, HttpStatus.CONFLICT, message)
                : new DomainException(DUPLICATE_CLOSURE_DAY, HttpStatus.CONFLICT, message, cause);
    }

    /**
     * Opens the Clinic again on a date that was a Closure Day. Fails with clinic-not-found when there is no such
     * Clinic, and with closure-day-not-found when the date is not one of its Closure Days.
     */
    @Transactional
    public void remove(UUID clinicId, LocalDate date) {
        clinics.get(clinicId);
        var closureDay = closureDays
                .findByClinicIdAndDate(clinicId, date)
                .orElseThrow(() -> new DomainException(
                        "closure-day-not-found",
                        HttpStatus.NOT_FOUND,
                        date + " is not a Closure Day of the Clinic " + clinicId));
        closureDays.delete(closureDay);
        log.info("Removed Closure Day {} from Clinic {}", date, clinicId);
    }

    /** The Closure Days of the Clinic, earliest first; fails with clinic-not-found when there is no such Clinic. */
    @Transactional(readOnly = true)
    public List<ClosureDay> list(UUID clinicId) {
        clinics.get(clinicId);
        return closureDays.findAllByClinicIdOrderByDateAsc(clinicId);
    }

    /** Whether this date is a Closure Day of the Clinic; false when there is no such Clinic. */
    @Transactional(readOnly = true)
    public boolean isClosureDay(UUID clinicId, LocalDate date) {
        return closureDays.existsByClinicIdAndDate(clinicId, date);
    }
}
