package vn.phsms.catalog.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
import vn.phsms.shared.Species;

/**
 * A vaccine type of the catalog, for one species, with the default interval from a Vaccination to the next dose and the
 * Service its Vaccinations are billed as. A deactivated Vaccine stays readable, so the Vaccination Records that name it
 * keep their history.
 */
@Entity
@Table(schema = "catalog", name = "vaccine")
public class Vaccine {

    @Id
    private UUID id;

    @Version
    private @Nullable Long version;

    private String name;

    @Enumerated(EnumType.STRING)
    private Species species;

    private int nextDoseIntervalDays;

    private UUID serviceId;

    private boolean active;

    private Instant createdAt;

    protected Vaccine() {
        // For JPA.
    }

    private Vaccine(String name, Species species, int nextDoseIntervalDays, UUID serviceId, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.species = species;
        this.nextDoseIntervalDays = nextDoseIntervalDays;
        this.serviceId = serviceId;
        this.active = true;
        this.createdAt = createdAt;
    }

    /** A new Vaccine, active from the start. */
    public static Vaccine create(String name, Species species, int nextDoseIntervalDays, UUID serviceId, Instant now) {
        return new Vaccine(name, species, nextDoseIntervalDays, serviceId, now);
    }

    /**
     * Replaces the Vaccine's name, interval to the next dose and Service, provided the Admin edited the version that is
     * stored; otherwise another change came first and this one fails with concurrent-modification. Its species never
     * changes, so the Vaccinations already given keep the species they were given to.
     */
    public void edit(String name, int nextDoseIntervalDays, UUID serviceId, long expectedVersion) {
        if (version == null || version != expectedVersion) {
            throw new ConcurrentModificationException();
        }
        this.name = name;
        this.nextDoseIntervalDays = nextDoseIntervalDays;
        this.serviceId = serviceId;
    }

    /** Stops the Vaccine being given; it keeps its history. Deactivating it again changes nothing. */
    public void deactivate() {
        this.active = false;
    }

    /** Fails with vaccine-deactivated unless the Vaccine is active. */
    public void requireActive() {
        if (!active) {
            throw new DomainException(
                    "vaccine-deactivated", HttpStatus.CONFLICT, "The Vaccine " + id + " is deactivated");
        }
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public Species species() {
        return species;
    }

    /** The days from a Vaccination to the Next Due Date it suggests. */
    public int nextDoseIntervalDays() {
        return nextDoseIntervalDays;
    }

    /** The Service of the price list each Vaccination is billed as. */
    public UUID serviceId() {
        return serviceId;
    }

    public boolean active() {
        return active;
    }

    /** The optimistic-lock version, which grows with every change. */
    public long savedVersion() {
        return Objects.requireNonNull(version, "A Vaccine has a version once it is saved");
    }
}
