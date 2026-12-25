package vn.phsms.visits.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.Instant;
import java.util.UUID;

/**
 * A Veterinarian's decision that a Visit goes on without an Anesthesia Consent, such as in an emergency: who decided,
 * when and why. It is never changed, and stays when an Anesthesia Consent is recorded afterwards.
 */
@Embeddable
public class WithoutAnesthesiaConsent {

    @Column(name = "without_anesthesia_consent_decided_by")
    private UUID decidedBy;

    @Column(name = "without_anesthesia_consent_decided_at")
    private Instant decidedAt;

    @Column(name = "without_anesthesia_consent_reason")
    private String reason;

    protected WithoutAnesthesiaConsent() {
        // For JPA.
    }

    /** Only {@link Visit} records one, while it is open. */
    WithoutAnesthesiaConsent(UUID decidedBy, String reason, Instant decidedAt) {
        this.decidedBy = decidedBy;
        this.reason = reason.strip();
        this.decidedAt = decidedAt;
    }

    /** The Veterinarian who decided it. */
    public UUID decidedBy() {
        return decidedBy;
    }

    public Instant decidedAt() {
        return decidedAt;
    }

    /** Never logged. */
    public String reason() {
        return reason;
    }
}
