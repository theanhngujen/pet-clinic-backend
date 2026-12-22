package vn.phsms.visits.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import vn.phsms.catalog.ActiveVaccine;

/**
 * A Vaccine of the catalog given to the Pet at a Visit, with the name it had then, and the date the Pet needs its next
 * dose. It never changes: a later Vaccination of the same Vaccine supersedes its Next Due Date without touching it.
 */
@Entity
@Table(schema = "visits", name = "vaccination")
public class Vaccination {

    @Id
    private UUID id;

    private UUID visitId;

    private UUID petId;

    private UUID vaccineId;

    private String vaccineName;

    private UUID vaccinatedBy;

    private Instant vaccinatedAt;

    private LocalDate nextDueDate;

    protected Vaccination() {
        // For JPA.
    }

    /** Only {@link Visit} records one. */
    Vaccination(
            UUID visitId,
            UUID petId,
            ActiveVaccine vaccine,
            UUID vaccinatedBy,
            Instant vaccinatedAt,
            LocalDate nextDueDate) {
        this.id = UUID.randomUUID();
        this.visitId = visitId;
        this.petId = petId;
        this.vaccineId = vaccine.vaccineId();
        this.vaccineName = vaccine.name();
        this.vaccinatedBy = vaccinatedBy;
        this.vaccinatedAt = vaccinatedAt;
        this.nextDueDate = nextDueDate;
    }

    public UUID id() {
        return id;
    }

    public UUID visitId() {
        return visitId;
    }

    public UUID vaccineId() {
        return vaccineId;
    }

    /** The name the Vaccine had when it was given. */
    public String vaccineName() {
        return vaccineName;
    }

    public Instant vaccinatedAt() {
        return vaccinatedAt;
    }

    /** Local date in Asia/Ho_Chi_Minh. */
    public LocalDate nextDueDate() {
        return nextDueDate;
    }
}
