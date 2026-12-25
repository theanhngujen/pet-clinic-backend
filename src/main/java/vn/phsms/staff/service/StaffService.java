package vn.phsms.staff.service;

import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.clinics.ClinicsFacade;
import vn.phsms.shared.Actor;
import vn.phsms.shared.DatabaseConstraint;
import vn.phsms.shared.DomainException;
import vn.phsms.shared.Role;
import vn.phsms.staff.StaffMemberDeactivated;
import vn.phsms.staff.StaffPasswordReset;
import vn.phsms.staff.entity.StaffMember;
import vn.phsms.staff.repository.StaffMemberRepository;

@Service
public class StaffService {

    private static final Logger log = LoggerFactory.getLogger(StaffService.class);
    private static final String USERNAME_TAKEN = "username-taken";
    /** The unique constraint PostgreSQL named for {@code staff.staff_member.username}. */
    private static final DatabaseConstraint USERNAME_CONSTRAINT = new DatabaseConstraint("staff_member_username_key");

    private final StaffMemberRepository staffMembers;
    private final ClinicsFacade clinics;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    /** Checked when the username is unknown, so a wrong username takes as long as a wrong password. */
    private final String unknownUsernameHash;

    StaffService(
            StaffMemberRepository staffMembers,
            ClinicsFacade clinics,
            PasswordEncoder passwordEncoder,
            ApplicationEventPublisher events,
            Clock clock) {
        this.staffMembers = staffMembers;
        this.clinics = clinics;
        this.passwordEncoder = passwordEncoder;
        this.events = events;
        this.clock = clock;
        this.unknownUsernameHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional(readOnly = true)
    public Optional<StaffMember> authenticate(String username, String password) {
        var staffMember = staffMembers.findByUsername(StaffMember.normalizeUsername(username));
        if (staffMember.isEmpty()) {
            passwordEncoder.matches(password, unknownUsernameHash);
            return Optional.empty();
        }
        // The password is checked first, so a deactivated staff member takes as long to refuse as a wrong password.
        return staffMember.filter(found -> found.passwordMatches(password, passwordEncoder) && found.active());
    }

    @Transactional(readOnly = true)
    public Optional<StaffMember> findById(UUID id) {
        return staffMembers.findById(id);
    }

    /**
     * Whether this is still the version of this staff member. If so, it stays so until the transaction of the caller
     * ends.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean holdAtVersion(UUID id, long version) {
        return staffMembers
                .findHeldById(id)
                .filter(held -> held.savedVersion() == version)
                .isPresent();
    }

    /** Creates a Veterinarian or Customer Service Staff member of one Clinic. */
    @Transactional
    public StaffMember create(String username, String password, Role role, UUID clinicId) {
        var newStaffMember = StaffMember.inClinic(username, password, role, clinicId, passwordEncoder, clock.instant());
        if (staffMembers.existsByUsername(newStaffMember.username())) {
            throw usernameTaken(newStaffMember.username());
        }
        clinics.requireActiveClinic(clinicId);
        StaffMember staffMember;
        try {
            staffMember = staffMembers.saveAndFlush(newStaffMember);
        } catch (DataIntegrityViolationException e) {
            if (USERNAME_CONSTRAINT.isViolatedBy(e)) {
                // Another request took the username between the check and the insert.
                throw new DomainException(
                        USERNAME_TAKEN, HttpStatus.CONFLICT, usernameTakenMessage(newStaffMember.username()), e);
            }
            throw e;
        }
        log.info("Created staff member {} of Clinic {}", staffMember.id(), clinicId);
        return staffMember;
    }

    /** Every staff member, Admins included, active or not, ordered by username. */
    @Transactional(readOnly = true)
    public List<StaffMember> list() {
        return staffMembers.findAllByOrderByUsernameAsc();
    }

    /** The staff member with this id; fails with staff-member-not-found when there is none. */
    @Transactional(readOnly = true)
    public StaffMember get(UUID id) {
        return staffMembers.findById(id).orElseThrow(() -> staffMemberNotFound(id));
    }

    /**
     * The active Veterinarians of this staff member's Clinic, ordered by username. Fails as {@link Actor#requireClinic}
     * does when the Clinic is another one.
     */
    @Transactional(readOnly = true)
    public List<StaffMember> activeVeterinariansOf(Actor staffMember, UUID clinicId) {
        staffMember.requireClinic(clinicId);
        return staffMembers.findByClinicIdAndRoleAndActiveTrueOrderByUsernameAsc(clinicId, Role.VETERINARIAN);
    }

    /** Fails with veterinarian-not-found unless this is an active Veterinarian of this Clinic. */
    @Transactional(readOnly = true)
    public void requireVeterinarianOf(UUID clinicId, UUID id) {
        if (!isVeterinarianOf(clinicId, id)) {
            throw new DomainException(
                    "veterinarian-not-found",
                    HttpStatus.NOT_FOUND,
                    "No active Veterinarian of the Clinic " + clinicId + " has the id " + id);
        }
    }

    /** Whether this is an active Veterinarian of this Clinic. */
    @Transactional(readOnly = true)
    public boolean isVeterinarianOf(UUID clinicId, UUID id) {
        return staffMembers
                .findById(id)
                .filter(found -> found.isActiveVeterinarianOf(clinicId))
                .isPresent();
    }

    /** The username of each of these staff members by their id. */
    @Transactional(readOnly = true)
    public Map<UUID, String> usernamesOf(Collection<UUID> ids) {
        return staffMembers.findAllById(ids).stream().collect(Collectors.toMap(StaffMember::id, StaffMember::username));
    }

    /** Moves a staff member to another active Clinic, if {@code expectedVersion} is still their version. */
    @Transactional
    public StaffMember move(UUID id, UUID clinicId, long expectedVersion) {
        var staffMember = get(id);
        clinics.requireActiveClinic(clinicId);
        staffMember.moveTo(clinicId, expectedVersion);
        // Flushed now, so the returned staff member carries their new version.
        var moved = staffMembers.saveAndFlush(staffMember);
        log.info("Moved staff member {} to Clinic {}", id, clinicId);
        return moved;
    }

    /**
     * Deactivates a staff member and publishes {@link StaffMemberDeactivated}: they can no longer sign in, and their
     * access tokens stop working at once.
     */
    @Transactional
    public StaffMember deactivate(UUID id) {
        var staffMember = get(id);
        staffMember.deactivate();
        var deactivated = staffMembers.saveAndFlush(staffMember);
        events.publishEvent(new StaffMemberDeactivated(id));
        log.info("Deactivated staff member {}", id);
        return deactivated;
    }

    /** Gives a staff member a new password and publishes {@link StaffPasswordReset}; the old one stops working. */
    @Transactional
    public void resetPassword(UUID id, String newPassword) {
        // Locked before the time is taken, so every Sign-In with the old password is saved by then and began earlier.
        var staffMember = staffMembers.findLockedById(id).orElseThrow(() -> staffMemberNotFound(id));
        var resetAt = clock.instant();
        staffMember.resetPassword(newPassword, passwordEncoder);
        staffMembers.save(staffMember);
        events.publishEvent(new StaffPasswordReset(id, resetAt));
        log.info("Reset the password of staff member {}", id);
    }

    /** Creates the first Admin, unless an Admin already exists. */
    @Transactional
    public void createFirstAdminUnlessOneExists(String username, String password) {
        if (staffMembers.existsByRole(Role.ADMIN)) {
            log.info("An Admin already exists; the first-Admin configuration is ignored");
            return;
        }
        var admin = staffMembers.save(StaffMember.admin(username, password, passwordEncoder, clock.instant()));
        log.info("Created the first Admin {}", admin.id());
    }

    private static DomainException staffMemberNotFound(UUID id) {
        return new DomainException("staff-member-not-found", HttpStatus.NOT_FOUND, "No staff member has the id " + id);
    }

    private static DomainException usernameTaken(String username) {
        return new DomainException(USERNAME_TAKEN, HttpStatus.CONFLICT, usernameTakenMessage(username));
    }

    private static String usernameTakenMessage(String username) {
        return "Another staff member already has the username " + username;
    }
}
