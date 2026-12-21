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
 * An item of the priced medicine catalog, dispensed to a Pet at a Clinic. A deactivated Medicine stays readable, so
 * the Prescriptions and Invoices that name it keep their history.
 */
@Entity
@Table(schema = "catalog", name = "medicine")
public class Medicine {

    @Id
    private UUID id;

    @Version
    private @Nullable Long version;

    private String name;

    private long price;

    private boolean active;

    private Instant createdAt;

    protected Medicine() {
        // For JPA.
    }

    private Medicine(String name, long price, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.price = price;
        this.active = true;
        this.createdAt = createdAt;
    }

    /** A new Medicine at this price per unit in whole VND, active from the start. */
    public static Medicine create(String name, long price, Instant now) {
        return new Medicine(name, price, now);
    }

    /**
     * Replaces the Medicine's name and price, provided the Admin edited the version that is stored; otherwise another
     * change came first and this one fails with concurrent-modification.
     */
    public void edit(String name, long price, long expectedVersion) {
        if (version == null || version != expectedVersion) {
            throw new ConcurrentModificationException();
        }
        this.name = name;
        this.price = price;
    }

    /** Stops the Medicine being prescribed; it keeps its history. Deactivating it again changes nothing. */
    public void deactivate() {
        this.active = false;
    }

    /** Fails with medicine-deactivated unless the Medicine is active. */
    public void requireActive() {
        if (!active) {
            throw new DomainException(
                    "medicine-deactivated", HttpStatus.CONFLICT, "The Medicine " + id + " is deactivated");
        }
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    /** The price per unit in whole VND. */
    public long price() {
        return price;
    }

    public boolean active() {
        return active;
    }

    /** The optimistic-lock version, which grows with every change. */
    public long savedVersion() {
        return Objects.requireNonNull(version, "A Medicine has a version once it is saved");
    }
}
