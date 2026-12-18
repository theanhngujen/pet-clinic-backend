package vn.phsms.clinics;

import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.phsms.clinics.service.ClinicService;

/** What other modules may ask of the clinics module. */
@Service
public class ClinicsFacade {

    private final ClinicService clinics;

    ClinicsFacade(ClinicService clinics) {
        this.clinics = clinics;
    }

    /**
     * Checks that a record of another module may be assigned to this Clinic: it fails with clinic-not-found when there
     * is no such Clinic, and with clinic-deactivated when the Clinic is deactivated.
     */
    public void requireActiveClinic(UUID clinicId) {
        clinics.get(clinicId).requireActive();
    }
}
