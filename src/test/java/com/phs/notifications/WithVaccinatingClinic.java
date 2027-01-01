package com.phs.notifications;

import static com.phs.catalog.CatalogApi.uniqueVaccineName;

import com.phs.support.ApiTest;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;

/**
 * Base for tests that start at 09:00 in Vietnam on Monday 1 June 2026 with a Clinic and a Vaccine for dogs whose next
 * dose is due 30 days later, on Wednesday 1 July.
 */
abstract class WithVaccinatingClinic extends ApiTest {

    /** 09:00 in Vietnam on 28 June, three days before a Next Due Date of 1 July. */
    protected static final Instant THREE_DAYS_BEFORE = Instant.parse("2026-06-28T02:00:00Z");

    protected UUID clinicId;
    protected String vaccineName;
    protected UUID vaccineId;

    @BeforeEach
    void createClinicAndVaccine() {
        clinicId = createUniqueClinic();
        vaccineName = uniqueVaccineName();
        vaccineId = createVaccineForDogs(vaccineName, 30);
    }

    protected void remindOfVaccinations() {
        runJob("VaccinationReminderJob.remind");
    }
}
