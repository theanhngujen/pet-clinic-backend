package vn.phsms.visits.entity;

import jakarta.persistence.Embeddable;
import java.time.LocalDate;
import vn.phsms.shared.ClinicTime;

/** A Vaccination as a Health Certificate lists it: the Vaccine, when it was given, and when the next dose is due. */
@Embeddable
public class CertifiedVaccination {

    private String vaccineName;

    private LocalDate vaccinatedOn;

    private LocalDate nextDueDate;

    protected CertifiedVaccination() {
        // For JPA.
    }

    /** Only {@link HealthCertificate} lists one. */
    CertifiedVaccination(Vaccination vaccination) {
        this.vaccineName = vaccination.vaccineName();
        this.vaccinatedOn = LocalDate.ofInstant(vaccination.vaccinatedAt(), ClinicTime.ZONE);
        this.nextDueDate = vaccination.nextDueDate();
    }

    /** The name the Vaccine had when it was given. */
    public String vaccineName() {
        return vaccineName;
    }

    /** Local date in Asia/Ho_Chi_Minh. */
    public LocalDate vaccinatedOn() {
        return vaccinatedOn;
    }

    /** Local date in Asia/Ho_Chi_Minh. */
    public LocalDate nextDueDate() {
        return nextDueDate;
    }
}
