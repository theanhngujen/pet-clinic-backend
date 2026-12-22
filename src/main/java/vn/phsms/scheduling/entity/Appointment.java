package vn.phsms.scheduling.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import vn.phsms.shared.DomainException;
import vn.phsms.shared.OptionalText;

/**
 * A promise to bring a Pet to a Clinic in a Time Slot for a Service Category. It records the Customer rather than their
 * Customer Account, because a Customer served at the front desk may have none.
 */
@Entity
@Table(schema = "scheduling", name = "appointment")
public class Appointment {

    /** How long before its Time Slot a Customer may still cancel an Appointment in the app. */
    private static final Duration CUSTOMER_CANCELLATION_NOTICE = Duration.ofHours(2);

    /** How long after the start of its Time Slot an Appointment that is still Booked becomes a No-Show. */
    private static final Duration NO_SHOW_DELAY = Duration.ofMinutes(30);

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

    private @Nullable String cancellationReason;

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
        this.note = OptionalText.strippedOrNull(note);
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

    /**
     * Cancels it for its Customer. Fails with appointment-not-booked in any state but Booked, and with
     * cancellation-window-closed when its Time Slot starts in less than 2 hours from {@code now}, or has started.
     */
    public void cancelByCustomer(LocalDateTime now) {
        requireBooked();
        if (now.plus(CUSTOMER_CANCELLATION_NOTICE).isAfter(startsAt)) {
            throw new DomainException(
                    "cancellation-window-closed",
                    HttpStatus.CONFLICT,
                    "A Customer can cancel the Appointment " + id + " only up to "
                            + CUSTOMER_CANCELLATION_NOTICE.toHours() + " hours before its Time Slot");
        }
        state = AppointmentState.CANCELLED;
    }

    /**
     * Cancels it for Customer Service Staff of its Clinic, at any time, for this reason. Fails with
     * appointment-not-booked in any state but Booked.
     */
    public void cancelByStaff(String reason) {
        requireBooked();
        state = AppointmentState.CANCELLED;
        cancellationReason = reason.strip();
    }

    /** Its Pet arrived at the Clinic. Fails with appointment-not-booked in any state but Booked. */
    public void checkIn() {
        requireBooked();
        state = AppointmentState.CHECKED_IN;
    }

    /** Its Visit was completed. Only a CheckedIn Appointment has a Visit, so any other state is a defect. */
    public void complete() {
        if (state != AppointmentState.CHECKED_IN) {
            throw new IllegalStateException("The Appointment " + id + " is not CheckedIn: its state is " + state);
        }
        state = AppointmentState.COMPLETED;
    }

    /** The latest start of a Time Slot whose Appointments are No-Shows at {@code now} when they are still Booked. */
    public static LocalDateTime latestNoShowStart(LocalDateTime now) {
        return now.minus(NO_SHOW_DELAY);
    }

    /** Its Pet did not arrive. Marking one that is not Booked, or whose Pet may still arrive, is a defect. */
    public void markNoShow(LocalDateTime now) {
        if (state != AppointmentState.BOOKED || startsAt.isAfter(latestNoShowStart(now))) {
            throw new IllegalStateException("The Appointment " + id + " is not a No-Show at " + now + ": its state is "
                    + state + " and its Time Slot starts at " + startsAt);
        }
        state = AppointmentState.NO_SHOW;
    }

    private void requireBooked() {
        if (state != AppointmentState.BOOKED) {
            throw new DomainException(
                    "appointment-not-booked",
                    HttpStatus.CONFLICT,
                    "The Appointment " + id + " is no longer Booked: its state is " + state);
        }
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

    /**
     * What the Clinic should know, as the Customer wrote it or told the front desk; they and the staff of that Clinic
     * may read it.
     */
    public Optional<String> note() {
        return Optional.ofNullable(note);
    }

    /** Why Customer Service Staff cancelled it, for the staff of its Clinic; empty when its Customer did. */
    public Optional<String> cancellationReason() {
        return Optional.ofNullable(cancellationReason);
    }
}
