package vn.phsms.clinics.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.DayOfWeek;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import vn.phsms.shared.ConcurrentModificationException;
import vn.phsms.shared.DomainException;

/** One physical location of the chain. A deactivated Clinic stays readable but accepts no Appointments. */
@Entity
@Table(schema = "clinics", name = "clinic")
public class Clinic {

    @Id
    private UUID id;

    @Version
    private @Nullable Long version;

    private String name;

    private String address;

    private String phone;

    private boolean active;

    private Instant createdAt;

    /** At most one per day of the week; a day without Opening Hours is closed. */
    @ElementCollection
    @CollectionTable(schema = "clinics", name = "opening_hours", joinColumns = @JoinColumn(name = "clinic_id"))
    private Set<OpeningHours> openingHours = new HashSet<>();

    /** At most one per Service Category; a Service Category without one cannot be booked at the Clinic. */
    @ElementCollection
    @CollectionTable(schema = "clinics", name = "slot_capacity", joinColumns = @JoinColumn(name = "clinic_id"))
    private Set<SlotCapacity> slotCapacities = new HashSet<>();

    protected Clinic() {
        // For JPA.
    }

    private Clinic(String name, String address, String phone, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.address = address;
        this.phone = phone;
        this.active = true;
        this.createdAt = createdAt;
    }

    /** A new Clinic, active from the start. */
    public static Clinic create(String name, String address, String phone, Instant now) {
        return new Clinic(name, address, phone, now);
    }

    /**
     * Replaces the Clinic's details, provided the Admin edited the version that is stored; otherwise another change
     * came first and this one fails with concurrent-modification.
     */
    public void edit(String name, String address, String phone, long expectedVersion) {
        requireVersion(expectedVersion);
        this.name = name;
        this.address = address;
        this.phone = phone;
    }

    /**
     * Replaces the Opening Hours of every day of the week: the given days are open, every other day is closed. Fails
     * with duplicate-day-of-week when a day is given twice. Like an edit, it fails with concurrent-modification unless
     * the Admin read the version that is stored.
     */
    public void replaceOpeningHours(Collection<OpeningHours> days, long expectedVersion) {
        requireVersion(expectedVersion);
        var distinctDays = days.stream().map(OpeningHours::dayOfWeek).distinct().count();
        if (distinctDays != days.size()) {
            throw new DomainException(
                    "duplicate-day-of-week", HttpStatus.BAD_REQUEST, "Each day of the week may have one Opening Hours");
        }
        openingHours.clear();
        openingHours.addAll(days);
    }

    /** The Opening Hours of the days the Clinic is open, from Monday to Sunday. */
    public List<OpeningHours> openingHours() {
        return openingHours.stream()
                .sorted(Comparator.comparing(OpeningHours::dayOfWeek))
                .toList();
    }

    /** The Opening Hours on this day of the week, or empty when the Clinic is closed on it. */
    public Optional<OpeningHours> openingHoursOn(DayOfWeek dayOfWeek) {
        return openingHours.stream()
                .filter(hours -> hours.dayOfWeek() == dayOfWeek)
                .findFirst();
    }

    /**
     * Replaces the Slot Capacity of every Service Category: the ones left out cannot be booked at the Clinic. Fails
     * with duplicate-service-category when a Service Category is given twice. Like an edit, it fails with
     * concurrent-modification unless the Admin read the version that is stored.
     */
    public void replaceSlotCapacities(Collection<SlotCapacity> capacities, long expectedVersion) {
        requireVersion(expectedVersion);
        var distinctCategories = capacities.stream()
                .map(SlotCapacity::serviceCategoryId)
                .distinct()
                .count();
        if (distinctCategories != capacities.size()) {
            throw new DomainException(
                    "duplicate-service-category",
                    HttpStatus.BAD_REQUEST,
                    "Each Service Category may have one Slot Capacity");
        }
        slotCapacities.clear();
        slotCapacities.addAll(capacities);
    }

    /** The Slot Capacities that are set, in a stable order. */
    public List<SlotCapacity> slotCapacities() {
        return slotCapacities.stream()
                .sorted(Comparator.comparing(SlotCapacity::serviceCategoryId))
                .toList();
    }

    /** The Slot Capacity of this Service Category: zero, so it cannot be booked here, when none is set. */
    public int slotCapacityOf(UUID serviceCategoryId) {
        return slotCapacities.stream()
                .filter(slotCapacity -> slotCapacity.serviceCategoryId().equals(serviceCategoryId))
                .mapToInt(SlotCapacity::capacity)
                .findFirst()
                .orElse(0);
    }

    private void requireVersion(long expectedVersion) {
        if (version == null || version != expectedVersion) {
            throw new ConcurrentModificationException();
        }
    }

    /** Stops the Clinic accepting Appointments; it keeps its history. Deactivating it again changes nothing. */
    public void deactivate() {
        this.active = false;
    }

    /** Fails with clinic-deactivated unless the Clinic is active, so nothing new is assigned to a deactivated one. */
    public void requireActive() {
        if (!active) {
            throw new DomainException(
                    "clinic-deactivated", HttpStatus.CONFLICT, "The Clinic " + id + " is deactivated");
        }
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String address() {
        return address;
    }

    public String phone() {
        return phone;
    }

    public boolean active() {
        return active;
    }

    /** The optimistic-lock version, which grows with every change. */
    public long savedVersion() {
        return Objects.requireNonNull(version, "A Clinic has a version once it is saved");
    }
}
