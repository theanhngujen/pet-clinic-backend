package vn.phsms.scheduling.entity;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * How many Appointments of one Service Category take a place in one Time Slot of a Clinic. Read only: the number
 * changes through the statements of {@code SlotUsageRepository}, which stay correct when Customers book at once.
 */
@Entity
@Table(schema = "scheduling", name = "slot_usage")
public class SlotUsage {

    @EmbeddedId
    private Key key;

    private int placesTaken;

    protected SlotUsage() {
        // For JPA.
    }

    public TimeSlot timeSlot() {
        return new TimeSlot(key.startsAt());
    }

    public int placesTaken() {
        return placesTaken;
    }

    /** A Time Slot of a Clinic for a Service Category. */
    @Embeddable
    public record Key(UUID clinicId, UUID serviceCategoryId, LocalDateTime startsAt) implements Serializable {

        private static final long serialVersionUID = 1L;
    }
}
