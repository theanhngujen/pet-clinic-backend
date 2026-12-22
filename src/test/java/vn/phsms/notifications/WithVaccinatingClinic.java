package vn.phsms.notifications;

import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.createVaccine;
import static vn.phsms.catalog.CatalogApi.fixedPriceService;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.catalog.CatalogApi.uniqueVaccineName;
import static vn.phsms.catalog.CatalogApi.vaccine;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import vn.phsms.support.ApiTest;
import vn.phsms.visits.VisitsApi;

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

    /** Creates a Vaccine for dogs whose next dose is due after this many days and returns its id. */
    protected UUID createVaccineForDogs(String name, int nextDoseIntervalDays) {
        var admin = asFirstAdmin();
        var serviceId = createService(
                        admin, fixedPriceService(createUniqueServiceCategory(), uniqueServiceName(), 250_000))
                .id();
        return createVaccine(admin, vaccine(name, "DOG", nextDoseIntervalDays, serviceId))
                .id();
    }

    /** Gives this Pet the Vaccine now, at a new walk-in Visit at this Clinic. */
    protected void vaccinateAt(UUID vaccinatingClinicId, UUID petId, UUID givenVaccineId) {
        var veterinarian = createStaffMember("VETERINARIAN", vaccinatingClinicId);
        var visitId = startVisit(
                asNewStaffMember("CUSTOMER_SERVICE_STAFF", vaccinatingClinicId),
                vaccinatingClinicId,
                petId,
                veterinarian.id());
        VisitsApi.vaccinate(
                signedIn(signIn(veterinarian.username(), veterinarian.password())), visitId, givenVaccineId);
    }

    protected void remindOfVaccinations() {
        runJob("VaccinationReminderJob.remind");
    }
}
