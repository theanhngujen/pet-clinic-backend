package vn.phsms.visits.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * What a Customer signed on paper before anesthesia: who signed, when, and a photo of the paper. One covers a whole
 * Visit. Another one recorded while the Visit is open replaces it; it then stays on record, but is no longer in force.
 */
@Entity
@Table(schema = "visits", name = "anesthesia_consent")
public class AnesthesiaConsent {

    @Id
    private UUID id;

    private UUID visitId;

    private String signerName;

    private LocalDateTime signedAt;

    private String photoKey;

    private UUID recordedBy;

    private Instant recordedAt;

    private @Nullable Instant replacedAt;

    protected AnesthesiaConsent() {
        // For JPA.
    }

    /** Only {@link Visit} records one, while it is open. */
    AnesthesiaConsent(
            UUID visitId,
            String signerName,
            LocalDateTime signedAt,
            String photoKey,
            UUID recordedBy,
            Instant recordedAt) {
        this.id = UUID.randomUUID();
        this.visitId = visitId;
        this.signerName = signerName.strip();
        this.signedAt = signedAt;
        this.photoKey = photoKey;
        this.recordedBy = recordedBy;
        this.recordedAt = recordedAt;
    }

    /** Leaves the later one in force in its place. */
    public void replaceWith(AnesthesiaConsent later) {
        if (!later.visitId.equals(visitId)) {
            throw new IllegalArgumentException("The Anesthesia Consent " + later.id + " is not of Visit " + visitId);
        }
        this.replacedAt = later.recordedAt;
    }

    public UUID id() {
        return id;
    }

    public UUID visitId() {
        return visitId;
    }

    /** Never logged. */
    public String signerName() {
        return signerName;
    }

    /** Local date and time in Asia/Ho_Chi_Minh, as on the paper. */
    public LocalDateTime signedAt() {
        return signedAt;
    }

    /** The key of the photo of the signed paper in object storage. */
    public String photoKey() {
        return photoKey;
    }

    /** The staff member who recorded it. */
    public UUID recordedBy() {
        return recordedBy;
    }

    public Instant recordedAt() {
        return recordedAt;
    }

    /** When a later one took its place; empty for the one in force. */
    public Optional<Instant> replacedAt() {
        return Optional.ofNullable(replacedAt);
    }

    boolean isInForce() {
        return replacedAt == null;
    }
}
