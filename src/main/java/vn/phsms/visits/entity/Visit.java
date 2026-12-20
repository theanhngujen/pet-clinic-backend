package vn.phsms.visits.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import vn.phsms.shared.ConcurrentModificationException;
import vn.phsms.shared.DomainException;

/**
 * One occasion on which a Pet is actually present at a Clinic, where a Veterinarian of that Clinic is assigned to it.
 * It starts at the check-in of an Appointment, or without one for a walk-in or an Emergency Visit.
 */
@Entity
@Table(schema = "visits", name = "visit")
public class Visit {

    /** Weights are kept to 10 grams. */
    private static final int WEIGHT_DECIMALS = 2;

    @Id
    private UUID id;

    @Version
    private @Nullable Long version;

    private @Nullable UUID appointmentId;

    private UUID customerId;

    private UUID petId;

    private UUID clinicId;

    private UUID veterinarianId;

    private boolean emergency;

    @Enumerated(EnumType.STRING)
    private VisitState state;

    private @Nullable BigDecimal weightKg;

    private Instant startedAt;

    private @Nullable Instant completedAt;

    protected Visit() {
        // For JPA.
    }

    private Visit(
            @Nullable UUID appointmentId,
            UUID customerId,
            UUID petId,
            UUID clinicId,
            UUID veterinarianId,
            boolean emergency,
            Instant startedAt) {
        this.id = UUID.randomUUID();
        this.appointmentId = appointmentId;
        this.customerId = customerId;
        this.petId = petId;
        this.clinicId = clinicId;
        this.veterinarianId = veterinarianId;
        this.emergency = emergency;
        this.state = VisitState.OPEN;
        this.startedAt = startedAt;
    }

    /** A new open Visit, started by the check-in of this Appointment. */
    public static Visit atCheckIn(
            UUID appointmentId, UUID customerId, UUID petId, UUID clinicId, UUID veterinarianId, Instant now) {
        return new Visit(appointmentId, customerId, petId, clinicId, veterinarianId, false, now);
    }

    /** A new open Visit without an Appointment: an Emergency Visit, or otherwise a walk-in. */
    public static Visit withoutAppointment(
            UUID customerId, UUID petId, UUID clinicId, UUID veterinarianId, boolean emergency, Instant now) {
        return new Visit(null, customerId, petId, clinicId, veterinarianId, emergency, now);
    }

    /**
     * Records what the Pet weighs, or corrects it, provided the edit is based on the version that is stored; otherwise
     * another change came first and this one fails with concurrent-modification. Fails with visit-not-open once the
     * Visit is completed.
     */
    public void recordWeight(BigDecimal weightKg, long expectedVersion) {
        requireOpen();
        if (version == null || version != expectedVersion) {
            throw new ConcurrentModificationException();
        }
        this.weightKg = weightKg.setScale(WEIGHT_DECIMALS, RoundingMode.UNNECESSARY);
    }

    /** Completes it. Fails with visit-not-open when it already is, and with weight-not-recorded without a weight. */
    public void complete(Instant now) {
        requireOpen();
        if (weightKg == null) {
            throw new DomainException(
                    "weight-not-recorded",
                    HttpStatus.CONFLICT,
                    "The Visit " + id + " cannot be completed before the weight of its Pet is recorded");
        }
        state = VisitState.COMPLETED;
        completedAt = now;
    }

    private void requireOpen() {
        if (state != VisitState.OPEN) {
            throw new DomainException(
                    "visit-not-open", HttpStatus.CONFLICT, "The Visit " + id + " is already completed");
        }
    }

    public UUID id() {
        return id;
    }

    /** The Appointment whose check-in started it; empty for a walk-in or an Emergency Visit. */
    public Optional<UUID> appointmentId() {
        return Optional.ofNullable(appointmentId);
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

    public UUID veterinarianId() {
        return veterinarianId;
    }

    public boolean emergency() {
        return emergency;
    }

    public VisitState state() {
        return state;
    }

    /** What the Pet weighs at this Visit; empty until it is recorded. */
    public Optional<BigDecimal> weightKg() {
        return Optional.ofNullable(weightKg);
    }

    public Instant startedAt() {
        return startedAt;
    }

    public Optional<Instant> completedAt() {
        return Optional.ofNullable(completedAt);
    }

    /** The optimistic-lock version, which grows with every change. */
    public long savedVersion() {
        return Objects.requireNonNull(version, "A Visit has a version once it is saved");
    }
}
