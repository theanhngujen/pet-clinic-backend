package vn.phsms.catalog.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.shared.ConcurrentModificationException;

/** A broad group a Customer picks when booking. A deactivated Service Category stays readable but cannot be booked. */
@Entity
@Table(schema = "catalog", name = "service_category")
public class ServiceCategory {

    @Id
    private UUID id;

    @Version
    private @Nullable Long version;

    private String name;

    private boolean active;

    private Instant createdAt;

    protected ServiceCategory() {
        // For JPA.
    }

    private ServiceCategory(String name, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.active = true;
        this.createdAt = createdAt;
    }

    /** A new Service Category, active from the start. */
    public static ServiceCategory create(String name, Instant now) {
        return new ServiceCategory(name, now);
    }

    /**
     * Gives the Service Category another name, provided the Admin read the version that is stored; otherwise another
     * change came first and this one fails with concurrent-modification.
     */
    public void rename(String name, long expectedVersion) {
        if (version == null || version != expectedVersion) {
            throw new ConcurrentModificationException();
        }
        this.name = name;
    }

    /** Stops the Service Category being booked; it keeps its history. Deactivating it again changes nothing. */
    public void deactivate() {
        this.active = false;
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public boolean active() {
        return active;
    }

    /** The optimistic-lock version, which grows with every change. */
    public long savedVersion() {
        return Objects.requireNonNull(version, "A Service Category has a version once it is saved");
    }
}
