package vn.phsms.clinics;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.clinics.service.ClinicService;
import vn.phsms.clinics.service.ClosureDayService;
import vn.phsms.shared.Actor;

/** What other modules may ask of the clinics module. */
@Service
public class ClinicsFacade {

    private final ClinicService clinics;
    private final ClosureDayService closureDays;

    ClinicsFacade(ClinicService clinics, ClosureDayService closureDays) {
        this.clinics = clinics;
        this.closureDays = closureDays;
    }

    /**
     * Checks that a record of another module may be assigned to this Clinic: it fails with clinic-not-found when there
     * is no such Clinic, and with clinic-deactivated when the Clinic is deactivated.
     */
    public void requireActiveClinic(UUID clinicId) {
        clinics.get(clinicId).requireActive();
    }

    /**
     * Checks that this actor may read the records other modules keep of this Clinic, active or not: it fails with
     * not-your-clinic for staff of another Clinic, and with clinic-not-found for an Admin when there is no such Clinic.
     */
    public void requireReadableBy(Actor reader, UUID clinicId) {
        reader.requireMayReadRecordsOf(clinicId);
        clinics.get(clinicId);
    }

    /**
     * Everything that decides whether the Clinic accepts Appointments of this Service Category on this date. Fails with
     * clinic-not-found when there is no such Clinic; whether the Service Category exists is the catalog's to say.
     */
    @Transactional(readOnly = true)
    public BookingDay bookingDay(UUID clinicId, UUID serviceCategoryId, LocalDate date) {
        var clinic = clinics.get(clinicId);
        var openingHours = clinic.openingHoursOn(date.getDayOfWeek())
                .map(hours -> new BookingDay.Hours(hours.opensAt(), hours.closesAt()));
        return new BookingDay(
                clinic.active(),
                closureDays.isClosureDay(clinicId, date),
                openingHours,
                clinic.slotCapacityOf(serviceCategoryId));
    }

    /** The name, address and phone of this Clinic, active or not; fails with clinic-not-found when there is none. */
    public ClinicDetails clinicDetails(UUID clinicId) {
        var clinic = clinics.get(clinicId);
        return new ClinicDetails(clinic.name(), clinic.address(), clinic.phone());
    }

    /** The current name of each of these Clinics by its id, active or not. */
    public Map<UUID, String> clinicNames(Collection<UUID> clinicIds) {
        return clinics.namesOf(clinicIds);
    }
}
