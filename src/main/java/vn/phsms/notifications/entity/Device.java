package vn.phsms.notifications.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** The one device a Customer gets notifications on: the one they signed in on last. */
@Entity
@Table(schema = "notifications", name = "device")
public class Device {

    @Id
    private UUID id;

    private UUID customerId;

    private String pushToken;

    @Enumerated(EnumType.STRING)
    private Language language;

    private Instant registeredAt;

    protected Device() {
        // For JPA.
    }

    private Device(UUID customerId, String pushToken, Language language, Instant registeredAt) {
        this.id = UUID.randomUUID();
        this.customerId = customerId;
        this.pushToken = pushToken;
        this.language = language;
        this.registeredAt = registeredAt;
    }

    public static Device register(UUID customerId, String pushToken, Language language, Instant now) {
        return new Device(customerId, pushToken, language, now);
    }

    /** Its Customer registered it once more, with its app now in this language. */
    public void registerAgain(Language reported, Instant now) {
        language = reported;
        registeredAt = now;
    }

    public UUID id() {
        return id;
    }

    /** Where Firebase Cloud Messaging delivers to. Never logged: whoever holds it can tell the device apart. */
    public String pushToken() {
        return pushToken;
    }

    public Language language() {
        return language;
    }
}
