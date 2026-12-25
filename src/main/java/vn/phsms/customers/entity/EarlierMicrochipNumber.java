package vn.phsms.customers.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A number that a Pet's Microchip had on record until staff corrected it, or until an implant replaced the Microchip:
 * who did, when and why. It never changes, and finds no Pet.
 */
@Entity
@Table(schema = "customers", name = "earlier_microchip_number")
public class EarlierMicrochipNumber {

    @Id
    private UUID id;

    private UUID petId;

    private String number;

    private UUID replacedBy;

    private Instant replacedAt;

    private String reason;

    protected EarlierMicrochipNumber() {
        // For JPA.
    }

    /** Only {@link Pet} makes one, when its number is corrected or its Microchip replaced. */
    EarlierMicrochipNumber(UUID petId, MicrochipNumber number, UUID replacedBy, String reason, Instant replacedAt) {
        this.id = UUID.randomUUID();
        this.petId = petId;
        this.number = number.digits();
        this.replacedBy = replacedBy;
        this.reason = reason.strip();
        this.replacedAt = replacedAt;
    }

    /** Never logged. */
    public MicrochipNumber number() {
        return new MicrochipNumber(number);
    }

    /** The staff member who corrected it, or implanted the Microchip that replaced it. */
    public UUID replacedBy() {
        return replacedBy;
    }

    public Instant replacedAt() {
        return replacedAt;
    }

    public String reason() {
        return reason;
    }
}
