package vn.phsms.visits;

import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.phsms.visits.service.VisitService;

/** What other modules may ask of the visits module. */
@Service
public class VisitsFacade {

    private final VisitService visits;

    VisitsFacade(VisitService visits) {
        this.visits = visits;
    }

    /**
     * Starts the Visit of an Appointment that is checked in at this Clinic, in the caller's transaction, and returns its
     * id. Fails with pet-not-found, pet-not-active, and with veterinarian-not-found unless the Veterinarian works at the
     * Clinic.
     */
    public UUID startAtCheckIn(UUID appointmentId, UUID clinicId, UUID petId, UUID veterinarianId) {
        return visits.startAtCheckIn(appointmentId, clinicId, petId, veterinarianId)
                .id();
    }
}
