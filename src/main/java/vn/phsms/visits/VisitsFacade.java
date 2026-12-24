package vn.phsms.visits;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.phsms.visits.service.VaccinationRecordService;
import vn.phsms.visits.service.VisitService;

/** What other modules may ask of the visits module. */
@Service
public class VisitsFacade {

    private final VisitService visits;
    private final VaccinationRecordService vaccinationRecords;

    VisitsFacade(VisitService visits, VaccinationRecordService vaccinationRecords) {
        this.visits = visits;
        this.vaccinationRecords = vaccinationRecords;
    }

    /**
     * Starts the Visit of an Appointment that is checked in at this Clinic, in the caller's transaction, and returns
     * its id. Fails with pet-not-found, pet-not-active, and with veterinarian-not-found unless the Veterinarian works
     * at the Clinic.
     */
    public UUID startAtCheckIn(UUID appointmentId, UUID clinicId, UUID petId, UUID veterinarianId) {
        return visits.startAtCheckIn(appointmentId, clinicId, petId, veterinarianId)
                .id();
    }

    /**
     * What the Invoice of this completed Visit charges: each Service performed and each prescribed Medicine. Fails with
     * visit-not-found when there is no such Visit. Not limited to a Clinic: the caller checks who may see it.
     */
    public VisitToInvoice toInvoice(UUID visitId) {
        return visits.toInvoice(visitId);
    }

    /** Checks that there is a Visit with this id, whatever its Clinic; fails with visit-not-found otherwise. */
    public void requireVisit(UUID visitId) {
        visits.requireVisit(visitId);
    }

    /**
     * The Vaccinations of every Clinic whose Next Due Date is from {@code from} to {@code to}, both included, earliest
     * due first. Superseded ones are left out; those of Pets that are no longer active are not. Not limited to a
     * Clinic: the caller checks who may see them.
     */
    public List<DueVaccination> vaccinationsDue(LocalDate from, LocalDate to) {
        return vaccinationRecords.dueWithin(from, to);
    }
}
