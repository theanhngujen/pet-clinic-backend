package vn.phsms.staff.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.phsms.shared.ConcurrentModificationException;
import vn.phsms.shared.DomainException;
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

    private @Nullable String recoveryPasswordHash;

    @Enumerated(EnumType.STRING)
    private Role role;

    private @Nullable UUID clinicId;

    private boolean active;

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
        this.active = true;
        this.createdAt = createdAt;
    }

    /** A new Admin, who belongs to no Clinic. */
    public static StaffMember admin(String username, String password, PasswordEncoder passwordEncoder, Instant now) {
        return new StaffMember(username, passwordEncoder.encode(password), Role.ADMIN, null, now);
    }

    /** A new Veterinarian or Customer Service Staff member, who belongs to exactly one Clinic. */
    public static StaffMember inClinic(
            String username, String password, Role role, UUID clinicId, PasswordEncoder passwordEncoder, Instant now) {
        if (role != Role.VETERINARIAN && role != Role.CUSTOMER_SERVICE_STAFF) {
            throw new DomainException(
                    "role-not-assignable",
                    HttpStatus.BAD_REQUEST,
                    "A staff member of a Clinic is a Veterinarian or Customer Service Staff, not " + role);
        }
        return new StaffMember(username, passwordEncoder.encode(password), role, clinicId, now);
    }

    /** Usernames are compared without surrounding spaces and without regard to case. */
    public static String normalizeUsername(String username) {
        return username.strip().toLowerCase(Locale.ROOT);
    }

    /**
     * Moves a Veterinarian or Customer Service Staff member to another Clinic, provided the Admin read the version that
     * is stored; otherwise another change came first and this one fails with concurrent-modification.
     */
    public void moveTo(UUID clinicId, long expectedVersion) {
        requireStaffOfAClinic();
        if (version == null || version != expectedVersion) {
            throw new ConcurrentModificationException();
        }
        this.clinicId = clinicId;
    }

    /**
     * Stops a Veterinarian or Customer Service Staff member signing in or acting with a token they already hold. They
     * stay on record. Deactivating them again changes nothing.
     */
    public void deactivate() {
        requireStaffOfAClinic();
        this.active = false;
    }

    /** Replaces the password of a Veterinarian or Customer Service Staff member; the old one stops working. */
    public void resetPassword(String newPassword, PasswordEncoder passwordEncoder) {
        requireStaffOfAClinic();
        this.passwordHash = passwordEncoder.encode(newPassword);
    }

    /** Replaces the password with one they chose themselves, also that of an Admin; the old one stops working. */
    public void changePassword(String newPassword, PasswordEncoder passwordEncoder) {
        this.passwordHash = passwordEncoder.encode(newPassword);
    }

    /**
     * Replaces the password of an Admin with this recovery password, unless it is the last one they were given: then
     * nothing changes and the answer is false.
     */
    public boolean recover(String recoveryPassword, PasswordEncoder passwordEncoder) {
        if (recoveryPasswordHash != null && passwordEncoder.matches(recoveryPassword, recoveryPasswordHash)) {
            return false;
        }
        this.passwordHash = passwordEncoder.encode(recoveryPassword);
        this.recoveryPasswordHash = passwordHash;
        return true;
    }

    /** Admins belong to no Clinic and are not managed like the staff of one. */
    private void requireStaffOfAClinic() {
        if (role == Role.ADMIN) {
            throw new DomainException(
                    "staff-member-is-admin", HttpStatus.CONFLICT, "Admins are not managed as staff of a Clinic");
        }
    }

    public boolean passwordMatches(String password, PasswordEncoder passwordEncoder) {
        return passwordEncoder.matches(password, passwordHash);
    }

    /**
     * Whether a Visit at this Clinic can be assigned to them. While it can, only they write the Surgeries they started.
     */
    public boolean isActiveVeterinarianOf(UUID clinicId) {
        return active && role == Role.VETERINARIAN && clinicId.equals(this.clinicId);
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

    /** False once the staff member is deactivated: they can no longer sign in. */
    public boolean active() {
        return active;
    }

    /** The optimistic-lock version, which grows with every change. */
    public long savedVersion() {
        return Objects.requireNonNull(version, "A staff member has a version once they are saved");
    }
}
