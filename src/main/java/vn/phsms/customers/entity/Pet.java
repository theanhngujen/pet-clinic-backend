package vn.phsms.customers.entity;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import vn.phsms.shared.ConcurrentModificationException;
import vn.phsms.shared.DomainException;
import vn.phsms.shared.OptionalText;
import vn.phsms.shared.Species;

/** A dog or a cat that belongs to exactly one Customer, for good: a Pet never moves to another Customer. */
@Entity
@Table(schema = "customers", name = "pet")
public class Pet {

    @Id
    private UUID id;

    @Version
    private @Nullable Long version;

    private UUID customerId;

    private String name;

    @Enumerated(EnumType.STRING)
    private Species species;

    private @Nullable String breed;

    @Enumerated(EnumType.STRING)
    private @Nullable Sex sex;

    private @Nullable LocalDate dateOfBirth;

    @Enumerated(EnumType.STRING)
    private PetStatus status;

    private @Nullable String photoKey;

    @Embedded
    private @Nullable Microchip microchip;

    private Instant createdAt;

    protected Pet() {
        // For JPA.
    }

    private Pet(UUID customerId, PetDetails details, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.customerId = customerId;
        this.status = PetStatus.ACTIVE;
        this.createdAt = createdAt;
        apply(details);
    }

    /** A new, active Pet of this Customer. */
    public static Pet of(Customer customer, PetDetails details, Instant now) {
        return new Pet(customer.id(), details, now);
    }

    /**
     * Replaces the Pet's details, provided the edit is based on the version that is stored; otherwise another change
     * came first and this one fails with concurrent-modification. A detail left out is cleared; the photo and the
     * Microchip stay.
     */
    public void edit(PetDetails details, long expectedVersion) {
        requireVersion(expectedVersion);
        apply(details);
    }

    /**
     * Shows the photo with this key in object storage, in place of the one the Pet has, provided the change is based on
     * the version that is stored; otherwise it fails with concurrent-modification.
     */
    public void attachPhoto(String photoKey, long expectedVersion) {
        requireVersion(expectedVersion);
        this.photoKey = photoKey;
    }

    /**
     * Records the Microchip the Pet already carries, with the date it was implanted if known. Fails with
     * pet-not-active, with pet-already-has-microchip, since another number is only a correction, and with
     * implantation-date-in-future.
     */
    public void recordMicrochip(MicrochipNumber number, @Nullable LocalDate implantedOn, LocalDate today) {
        requireActive();
        if (microchip != null) {
            throw new DomainException(
                    "pet-already-has-microchip",
                    HttpStatus.CONFLICT,
                    "The Pet " + id + " has a Microchip already; correct its number instead");
        }
        if (implantedOn != null && implantedOn.isAfter(today)) {
            throw new DomainException(
                    "implantation-date-in-future",
                    HttpStatus.BAD_REQUEST,
                    "A Microchip is recorded after it was implanted, not before");
        }
        this.microchip = new Microchip(number, implantedOn);
    }

    /**
     * Gives the Pet's Microchip its correct number and returns the one it had, with why it was wrong; empty, and
     * nothing changes, when it has this number already. The implantation date stays. Fails with pet-not-active, with
     * pet-has-no-microchip, and with concurrent-modification unless the change is based on the version that is stored.
     */
    public Optional<EarlierMicrochipNumber> correctMicrochipNumber(
            MicrochipNumber number, String reason, UUID staffMemberId, Instant now, long expectedVersion) {
        requireActive();
        if (microchip == null) {
            throw new DomainException(
                    "pet-has-no-microchip", HttpStatus.CONFLICT, "The Pet " + id + " has no Microchip on record");
        }
        if (microchip.number().equals(number)) {
            return Optional.empty();
        }
        requireVersion(expectedVersion);
        var earlierNumber = new EarlierMicrochipNumber(id, microchip.number(), staffMemberId, reason, now);
        this.microchip = new Microchip(number, microchip.implantedOn().orElse(null));
        return Optional.of(earlierNumber);
    }

    /** The Pet died: it stays on record for its history but is no longer served. */
    public void markDeceased() {
        this.status = PetStatus.DECEASED;
    }

    /** The Customer gave the Pet away or lost it: it stays on record for its history but is no longer served. */
    public void markNoLongerOwned() {
        this.status = PetStatus.NO_LONGER_OWNED;
    }

    /**
     * Fails with pet-not-active unless the Pet is active, so nothing is booked for a deceased or given away Pet, and it
     * gets no Microchip.
     */
    public void requireActive() {
        if (status != PetStatus.ACTIVE) {
            throw new DomainException("pet-not-active", HttpStatus.CONFLICT, "The Pet " + id + " is no longer active");
        }
    }

    private void requireVersion(long expectedVersion) {
        if (version == null || version != expectedVersion) {
            throw new ConcurrentModificationException();
        }
    }

    private void apply(PetDetails details) {
        this.name = details.name().strip();
        this.species = details.species();
        this.breed = OptionalText.strippedOrNull(details.breed());
        this.sex = details.sex();
        this.dateOfBirth = details.dateOfBirth();
    }

    public UUID id() {
        return id;
    }

    public UUID customerId() {
        return customerId;
    }

    public String name() {
        return name;
    }

    public Species species() {
        return species;
    }

    public Optional<String> breed() {
        return Optional.ofNullable(breed);
    }

    public Optional<Sex> sex() {
        return Optional.ofNullable(sex);
    }

    public Optional<LocalDate> dateOfBirth() {
        return Optional.ofNullable(dateOfBirth);
    }

    public PetStatus status() {
        return status;
    }

    /** The key of the Pet's photo in object storage; empty when it has none. */
    public Optional<String> photoKey() {
        return Optional.ofNullable(photoKey);
    }

    /**
     * The Microchip the Pet carries; empty when none is on record. No other active Pet has its number; a Pet that is no
     * longer active keeps it on record.
     */
    public Optional<Microchip> microchip() {
        return Optional.ofNullable(microchip);
    }

    /** The optimistic-lock version, which grows with every change. */
    public long savedVersion() {
        return Objects.requireNonNull(version, "A Pet has a version once it is saved");
    }
}
