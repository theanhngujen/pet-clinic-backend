package vn.phsms.clinics.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** A date on which a Clinic accepts no Appointments, such as a public holiday. A Clinic has each date at most once. */
@Entity
@Table(schema = "clinics", name = "closure_day")
public class ClosureDay {

    @Id
    private UUID id;

    private UUID clinicId;

    private LocalDate date;

    private Instant createdAt;

    protected ClosureDay() {
        // For JPA.
    }

    private ClosureDay(UUID clinicId, LocalDate date, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.clinicId = clinicId;
        this.date = date;
        this.createdAt = createdAt;
    }

    /** A new Closure Day of the Clinic on this date. */
    public static ClosureDay create(Clinic clinic, LocalDate date, Instant now) {
        return new ClosureDay(clinic.id(), date, now);
    }

    public UUID clinicId() {
        return clinicId;
    }

    public LocalDate date() {
        return date;
    }
}
