package vn.phsms.catalog.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import vn.phsms.shared.ConcurrentModificationException;
import vn.phsms.shared.DomainException;

/**
 * A broad group picked when booking, by Customers too unless an Admin left its booking to staff only. A deactivated
 * Service Category stays readable but cannot be booked.
 */
@Entity
@Table(schema = "catalog", name = "service_category")
public class ServiceCategory {

    @Id
    private UUID id;

    @Version
    private @Nullable Long version;

    private String name;

    /** Whether only staff book it, as for surgery: Customers phone the Clinic instead. */
    private boolean bookedByStaffOnly;

    private boolean active;

    private Instant createdAt;

    protected ServiceCategory() {
        // For JPA.
    }

    private ServiceCategory(String name, boolean bookedByStaffOnly, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.bookedByStaffOnly = bookedByStaffOnly;
        this.active = true;
        this.createdAt = createdAt;
    }

    /** A new Service Category, active from the start. */
    public static ServiceCategory create(String name, boolean bookedByStaffOnly, Instant now) {
        return new ServiceCategory(name, bookedByStaffOnly, now);
    }

    /**
     * Replaces the Service Category's name and whether only staff book it, provided the Admin edited the version that
     * is stored; otherwise another change came first and this one fails with concurrent-modification. Appointments that
     * are booked already stay as they are.
     */
    public void edit(String name, boolean bookedByStaffOnly, long expectedVersion) {
        if (version == null || version != expectedVersion) {
            throw new ConcurrentModificationException();
        }
        this.name = name;
        this.bookedByStaffOnly = bookedByStaffOnly;
    }

    /** Stops the Service Category being booked; it keeps its history. Deactivating it again changes nothing. */
    public void deactivate() {
        this.active = false;
    }

    /** Fails with service-category-deactivated unless the Service Category is active. */
    public void requireActive() {
        if (!active) {
            throw new DomainException(
                    "service-category-deactivated",
                    HttpStatus.CONFLICT,
                    "The Service Category " + id + " is deactivated");
        }
    }

    /**
     * Fails with service-category-deactivated unless the Service Category is active, and with
     * service-category-booked-by-staff-only when Customers have to phone the Clinic to book it.
     */
    public void requireBookableByCustomers() {
        requireActive();
        if (bookedByStaffOnly) {
            throw new DomainException(
                    "service-category-booked-by-staff-only",
                    HttpStatus.CONFLICT,
                    "The Service Category " + id + " is booked by staff only: phone the Clinic");
        }
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public boolean bookedByStaffOnly() {
        return bookedByStaffOnly;
    }

    public boolean active() {
        return active;
    }

    /** The optimistic-lock version, which grows with every change. */
    public long savedVersion() {
        return Objects.requireNonNull(version, "A Service Category has a version once it is saved");
    }
}
