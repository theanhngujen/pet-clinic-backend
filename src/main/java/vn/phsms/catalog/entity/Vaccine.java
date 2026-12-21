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
import vn.phsms.shared.ConcurrentModificationException;
import vn.phsms.shared.Species;

/**
 * A vaccine type of the catalog, for one species, with the default interval from a Vaccination to the next dose. A
 * deactivated Vaccine stays readable, so the Vaccination Records that name it keep their history.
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

    private boolean active;

    private Instant createdAt;

    protected Vaccine() {
        // For JPA.
    }

    private Vaccine(String name, Species species, int nextDoseIntervalDays, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.species = species;
        this.nextDoseIntervalDays = nextDoseIntervalDays;
        this.active = true;
        this.createdAt = createdAt;
    }

    /** A new Vaccine, active from the start. */
    public static Vaccine create(String name, Species species, int nextDoseIntervalDays, Instant now) {
        return new Vaccine(name, species, nextDoseIntervalDays, now);
    }

    /**
     * Replaces the Vaccine's name and interval to the next dose, provided the Admin edited the version that is stored;
     * otherwise another change came first and this one fails with concurrent-modification. Its species never changes,
     * so the Vaccinations already given keep the species they were given to.
     */
    public void edit(String name, int nextDoseIntervalDays, long expectedVersion) {
        if (version == null || version != expectedVersion) {
            throw new ConcurrentModificationException();
        }
        this.name = name;
        this.nextDoseIntervalDays = nextDoseIntervalDays;
    }

    /** Stops the Vaccine being given; it keeps its history. Deactivating it again changes nothing. */
    public void deactivate() {
        this.active = false;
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

    public boolean active() {
        return active;
    }

    /** The optimistic-lock version, which grows with every change. */
    public long savedVersion() {
        return Objects.requireNonNull(version, "A Vaccine has a version once it is saved");
    }
}
