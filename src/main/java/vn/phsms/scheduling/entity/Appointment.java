package vn.phsms.scheduling.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A promise to bring a Pet to a Clinic in a Time Slot for a Service Category. It records the Customer rather than
 * their Customer Account, because a Customer served at the front desk may have none.
 */
@Entity
@Table(schema = "scheduling", name = "appointment")
public class Appointment {

    @Id
    private UUID id;

    @Version
    private @Nullable Long version;

    private UUID customerId;

    private UUID petId;

    private UUID clinicId;

    private UUID serviceCategoryId;

    private LocalDateTime startsAt;

    @Enumerated(EnumType.STRING)
    private AppointmentState state;

    private @Nullable String note;

    private Instant createdAt;

    protected Appointment() {
        // For JPA.
    }

    private Appointment(
            UUID customerId,
            UUID petId,
            UUID clinicId,
            UUID serviceCategoryId,
            TimeSlot timeSlot,
            @Nullable String note,
            Instant createdAt) {
        this.id = UUID.randomUUID();
        this.customerId = customerId;
        this.petId = petId;
        this.clinicId = clinicId;
        this.serviceCategoryId = serviceCategoryId;
        this.startsAt = timeSlot.startsAt();
        this.state = AppointmentState.BOOKED;
        this.note = note == null || note.isBlank() ? null : note.strip();
        this.createdAt = createdAt;
    }

    /** A new Appointment, Booked from the start; a blank note is left out. */
    public static Appointment book(
            UUID customerId,
            UUID petId,
            UUID clinicId,
            UUID serviceCategoryId,
            TimeSlot timeSlot,
            @Nullable String note,
            Instant now) {
        return new Appointment(customerId, petId, clinicId, serviceCategoryId, timeSlot, note, now);
    }

    public UUID id() {
        return id;
    }

    public UUID customerId() {
        return customerId;
    }

    public UUID petId() {
        return petId;
    }

    public UUID clinicId() {
        return clinicId;
    }

    public UUID serviceCategoryId() {
        return serviceCategoryId;
    }

    public TimeSlot timeSlot() {
        return new TimeSlot(startsAt);
    }

    public AppointmentState state() {
        return state;
    }

    /** What the Customer wants the Clinic to know; they and the staff of that Clinic may read it. */
    public Optional<String> note() {
        return Optional.ofNullable(note);
    }
}
