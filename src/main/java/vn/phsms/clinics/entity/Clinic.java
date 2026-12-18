package vn.phsms.clinics.entity;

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
        if (version == null || version != expectedVersion) {
            throw new ConcurrentModificationException();
        }
        this.name = name;
        this.address = address;
        this.phone = phone;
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
