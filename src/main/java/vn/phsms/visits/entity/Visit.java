package vn.phsms.visits.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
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

    private @Nullable String symptoms;

    private @Nullable String diagnosis;

    private @Nullable String treatmentPlan;

    private @Nullable String internalNote;

    /**
     * In the order they were added. Only ever appended to: the database lets the application insert Addenda but never
     * update or delete them, so replacing this list would fail.
     */
    @ElementCollection
    @CollectionTable(schema = "visits", name = "addendum", joinColumns = @JoinColumn(name = "visit_id"))
    @OrderColumn(name = "position")
    private List<Addendum> addenda = new ArrayList<>();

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

    /**
     * A new open Visit, started by the check-in of this Appointment. Without an Appointment it is an Emergency Visit,
     * or otherwise a walk-in.
     */
    public static Visit start(
            @Nullable UUID appointmentId,
            UUID customerId,
            UUID petId,
            UUID clinicId,
            UUID veterinarianId,
            boolean emergency,
            Instant now) {
        return new Visit(appointmentId, customerId, petId, clinicId, veterinarianId, emergency, now);
    }

    /**
     * Records what the Pet weighs, or corrects it, provided the edit is based on the version that is stored; otherwise
     * another change came first and this one fails with concurrent-modification. Fails with visit-not-open once the
     * Visit is completed.
     */
    public void recordWeight(BigDecimal weightKg, long expectedVersion) {
        requireOpen();
        requireVersion(expectedVersion);
        this.weightKg = weightKg.setScale(WEIGHT_DECIMALS, RoundingMode.UNNECESSARY);
    }

    /**
     * Replaces the Medical Record, provided the edit is based on the version that is stored; otherwise another change
     * came first and this one fails with concurrent-modification. Only the assigned Veterinarian writes it: anyone
     * else fails with not-assigned-veterinarian. Fails with medical-record-locked once the Visit is completed: from
     * then on only Addenda can be added.
     */
    public void writeMedicalRecord(UUID writtenBy, MedicalRecord medicalRecord, long expectedVersion) {
        if (!writtenBy.equals(veterinarianId)) {
            throw new DomainException(
                    "not-assigned-veterinarian",
                    HttpStatus.FORBIDDEN,
                    "Only the Veterinarian assigned to Visit " + id + " writes its Medical Record");
        }
        if (state != VisitState.OPEN) {
            throw new DomainException(
                    "medical-record-locked",
                    HttpStatus.CONFLICT,
                    "The Medical Record of Visit " + id + " is locked since the Visit was completed");
        }
        requireVersion(expectedVersion);
        this.symptoms = medicalRecord.symptoms();
        this.diagnosis = medicalRecord.diagnosis();
        this.treatmentPlan = medicalRecord.treatmentPlan();
        this.internalNote = medicalRecord.internalNote();
    }

    /**
     * Adds an Addendum to the locked Medical Record, written by this Veterinarian now. Fails with
     * medical-record-not-locked while the Visit is open: until then the Medical Record itself is written.
     */
    public void addAddendum(UUID authorId, String text, Instant now) {
        if (state == VisitState.OPEN) {
            throw new DomainException(
                    "medical-record-not-locked",
                    HttpStatus.CONFLICT,
                    "The Medical Record of Visit " + id + " takes Addenda only once the Visit is completed");
        }
        addenda.add(new Addendum(authorId, text, now));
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

    private void requireVersion(long expectedVersion) {
        if (version == null || version != expectedVersion) {
            throw new ConcurrentModificationException();
        }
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

    public MedicalRecord medicalRecord() {
        return new MedicalRecord(symptoms, diagnosis, treatmentPlan, internalNote);
    }

    /** The Addenda of the locked Medical Record, in the order they were added. */
    public List<Addendum> addenda() {
        return List.copyOf(addenda);
    }

    /** The optimistic-lock version, which grows with every change. */
    public long savedVersion() {
        return Objects.requireNonNull(version, "A Visit has a version once it is saved");
    }
}
