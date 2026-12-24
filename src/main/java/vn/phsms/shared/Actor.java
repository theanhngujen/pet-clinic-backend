package vn.phsms.shared;

import java.io.Serial;
import java.io.Serializable;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;

/**
 * Who is making the current request: a staff member's or Customer Account's id, their role, and the Clinic a
 * Veterinarian or Customer Service Staff member belongs to ({@code clinicId} is null for Admins and Customers). The
 * Clinic is read again on every request, so a staff member who is moved acts for the new Clinic at once. Read it
 * through {@link CurrentActor}.
 */
public record Actor(UUID id, Role role, @Nullable UUID clinicId) implements Serializable {

    @Serial
    private static final long serialVersionUID = 2L;

    /**
     * Fails with not-your-clinic unless this is a staff member of that Clinic. It refuses Admins too, who change no
     * record of a Clinic: what they may read checks {@link #readsRecordsOf} instead.
     */
    public void requireClinic(UUID requiredClinicId) {
        if (!requiredClinicId.equals(clinicId)) {
            throw notYourClinic(requiredClinicId);
        }
    }

    /** Whether this actor may read the records of that Clinic: its own staff and every Admin may. */
    public boolean readsRecordsOf(UUID ownerClinicId) {
        return role == Role.ADMIN || ownerClinicId.equals(clinicId);
    }

    /** Fails with not-your-clinic unless this actor may read the records of that Clinic. */
    public void requireReadsRecordsOf(UUID ownerClinicId) {
        if (!readsRecordsOf(ownerClinicId)) {
            throw notYourClinic(ownerClinicId);
        }
    }

    private static DomainException notYourClinic(UUID clinicId) {
        return new DomainException(
                "not-your-clinic",
                HttpStatus.FORBIDDEN,
                "Only the staff of the Clinic " + clinicId + " can reach its records");
    }
}
