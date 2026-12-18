package vn.phsms.staff.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.phsms.shared.Role;

/** An Admin, Veterinarian or Customer Service Staff member who signs in with a username and password. */
@Entity
@Table(schema = "staff", name = "staff_member")
public class StaffMember {

    @Id
    private UUID id;

    @Version
    private @Nullable Long version;

    private String username;

    private String passwordHash;

    @Enumerated(EnumType.STRING)
    private Role role;

    private @Nullable UUID clinicId;

    private Instant createdAt;

    protected StaffMember() {
        // For JPA.
    }

    private StaffMember(String username, String passwordHash, Role role, @Nullable UUID clinicId, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.username = normalizeUsername(username);
        this.passwordHash = passwordHash;
        this.role = role;
        this.clinicId = clinicId;
        this.createdAt = createdAt;
    }

    /** A new Admin, who belongs to no Clinic. */
    public static StaffMember admin(String username, String password, PasswordEncoder passwordEncoder, Instant now) {
        return new StaffMember(username, passwordEncoder.encode(password), Role.ADMIN, null, now);
    }

    /** Usernames are compared without surrounding spaces and without regard to case. */
    public static String normalizeUsername(String username) {
        return username.strip().toLowerCase(Locale.ROOT);
    }

    public boolean passwordMatches(String password, PasswordEncoder passwordEncoder) {
        return passwordEncoder.matches(password, passwordHash);
    }

    public UUID id() {
        return id;
    }

    public String username() {
        return username;
    }

    public Role role() {
        return role;
    }

    public Optional<UUID> clinicId() {
        return Optional.ofNullable(clinicId);
    }
}
