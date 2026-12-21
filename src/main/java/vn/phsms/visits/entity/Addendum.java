package vn.phsms.visits.entity;

import jakarta.persistence.Embeddable;
import java.time.Instant;
import java.util.UUID;

/** A timestamped note a Veterinarian added to a locked Medical Record; it is never changed or removed. */
@Embeddable
public class Addendum {

    private UUID authorId;

    private String text;

    private Instant addedAt;

    protected Addendum() {
        // For JPA.
    }

    Addendum(UUID authorId, String text, Instant addedAt) {
        this.authorId = authorId;
        this.text = text;
        this.addedAt = addedAt;
    }

    /** The Veterinarian who added it. */
    public UUID authorId() {
        return authorId;
    }

    public String text() {
        return text;
    }

    public Instant addedAt() {
        return addedAt;
    }
}
