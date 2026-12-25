package vn.phsms.customers.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.shared.ConcurrentModificationException;
import vn.phsms.shared.OptionalText;

/**
 * The owner of one or more Pets, identified by phone number and shared by every Clinic. Only Customer Service Staff
 * change the phone number, for example when it was mistyped (ADR 0001).
 */
@Entity
@Table(schema = "customers", name = "customer")
public class Customer {

    @Id
    private UUID id;

    @Version
    private @Nullable Long version;

    private @Nullable String name;

    private String phoneNumber;

    private @Nullable String email;

    private @Nullable String address;

    private Instant createdAt;

    protected Customer() {
        // For JPA.
    }

    private Customer(@Nullable String name, PhoneNumber phoneNumber, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.phoneNumber = phoneNumber.e164();
        this.createdAt = createdAt;
    }

    /**
     * A Customer who signed up in the app before any Clinic served them: known only by their verified phone number
     * until they give their name.
     */
    public static Customer signedUp(PhoneNumber phoneNumber, Instant now) {
        return new Customer(null, phoneNumber, now);
    }

    /**
     * A Customer whom Customer Service Staff serve at the front desk without the app: a name and a phone number. A
     * Customer Account attaches to them when they later sign in with that number.
     */
    public static Customer createdAtFrontDesk(String name, PhoneNumber phoneNumber, Instant now) {
        return new Customer(name.strip(), phoneNumber, now);
    }

    /**
     * Replaces the Customer's name and contact details, provided the edit is based on the version that is stored;
     * otherwise another change came first and this one fails with concurrent-modification. A blank contact detail is
     * cleared. The phone number never changes here.
     */
    public void editDetails(String name, @Nullable String email, @Nullable String address, long expectedVersion) {
        requireVersion(expectedVersion);
        this.name = name.strip();
        this.email = OptionalText.strippedOrNull(email);
        this.address = OptionalText.strippedOrNull(address);
    }

    /**
     * Gives the Customer another phone number, provided the change is based on the version that is stored; otherwise
     * another change came first and this one fails with concurrent-modification.
     */
    public void changePhoneNumber(PhoneNumber newPhoneNumber, long expectedVersion) {
        requireVersion(expectedVersion);
        this.phoneNumber = newPhoneNumber.e164();
    }

    private void requireVersion(long expectedVersion) {
        if (version == null || version != expectedVersion) {
            throw new ConcurrentModificationException();
        }
    }

    public UUID id() {
        return id;
    }

    public Optional<String> name() {
        return Optional.ofNullable(name);
    }

    public PhoneNumber phoneNumber() {
        return new PhoneNumber(phoneNumber);
    }

    public Optional<String> email() {
        return Optional.ofNullable(email);
    }

    public Optional<String> address() {
        return Optional.ofNullable(address);
    }

    /** The optimistic-lock version, which grows with every change. */
    public long savedVersion() {
        return Objects.requireNonNull(version, "A Customer has a version once they are saved");
    }
}
