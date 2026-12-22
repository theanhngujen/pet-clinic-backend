package vn.phsms.notifications.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * The record that a Customer was notified of an Appointment, an Invoice or a Vaccination, so they are not notified of
 * it again.
 */
@Entity
@Table(schema = "notifications", name = "sent_notification")
public class SentNotification {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    private NotificationKind kind;

    private UUID subjectId;

    private UUID customerId;

    private Instant sentAt;

    protected SentNotification() {
        // For JPA.
    }

    /** A notification of this kind about the Appointment, Invoice or Vaccination with the id {@code subjectId}. */
    public SentNotification(NotificationKind kind, UUID subjectId, UUID customerId, Instant now) {
        this.id = UUID.randomUUID();
        this.kind = kind;
        this.subjectId = subjectId;
        this.customerId = customerId;
        this.sentAt = now;
    }
}
