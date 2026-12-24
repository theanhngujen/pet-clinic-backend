package vn.phsms.auth.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One person being signed in to one of the apps on one device. Its refresh tokens keep it alive. */
@Entity
@Table(schema = "auth", name = "sign_in")
public class SignIn {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    private App app;

    private UUID personId;

    private Instant startedAt;

    private @Nullable Instant revokedAt;

    protected SignIn() {
        // For JPA.
    }

    private SignIn(App app, UUID personId, Instant startedAt) {
        this.id = UUID.randomUUID();
        this.app = app;
        this.personId = personId;
        this.startedAt = startedAt;
    }

    /** The staff member or the Customer Account with this id began to sign in to this app at {@code startedAt}. */
    public static SignIn start(App app, UUID personId, Instant startedAt) {
        return new SignIn(app, personId, startedAt);
    }

    public UUID id() {
        return id;
    }

    public App app() {
        return app;
    }

    /** Ends the Sign-In: none of its refresh tokens works from now on. Ending it again changes nothing. */
    public void revoke(Instant now) {
        if (revokedAt == null) {
            revokedAt = now;
        }
    }

    /** Whether none of its refresh tokens works any more. */
    public boolean revoked() {
        return revokedAt != null;
    }

    /** The id of a staff member in the web app, of a Customer Account in the mobile app. */
    public UUID personId() {
        return personId;
    }
}
