package vn.phsms.staff;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.phsms.staff.entity.StaffMember;
import vn.phsms.staff.service.StaffService;

/** What other modules may ask of the staff module. */
@Service
public class StaffFacade {

    private final StaffService staff;

    StaffFacade(StaffService staff) {
        this.staff = staff;
    }

    /** The staff member with this username and password, as {@link StaffService#authenticate} finds them. */
    public Optional<ActiveStaffMember> authenticate(String username, String password, String clientAddress) {
        return staff.authenticate(username, password, clientAddress).map(StaffFacade::toActiveStaffMember);
    }

    /** The staff member with this id as they are now, or empty when there is none or they are deactivated. */
    public Optional<ActiveStaffMember> findActive(UUID id) {
        return staff.findById(id).filter(StaffMember::active).map(StaffFacade::toActiveStaffMember);
    }

    /**
     * Whether the staff member is still as they were read here, with the same password. If so, they stay so until the
     * transaction of the caller ends: a change of them waits for it.
     */
    public boolean holdUnchanged(ActiveStaffMember staffMember) {
        return staff.holdAtVersion(staffMember.id(), staffMember.version());
    }

    /**
     * Checks that this is an active Veterinarian of this Clinic. Fails as {@link StaffService#requireVeterinarianOf}
     * does otherwise, also for a Veterinarian of another Clinic.
     */
    public void requireVeterinarianOf(UUID clinicId, UUID staffMemberId) {
        staff.requireVeterinarianOf(clinicId, staffMemberId);
    }

    /** Whether this is an active Veterinarian of this Clinic: not one who was deactivated or moved to another one. */
    public boolean isVeterinarianOf(UUID clinicId, UUID staffMemberId) {
        return staff.isVeterinarianOf(clinicId, staffMemberId);
    }

    /** The username of each of these staff members by their id, active or not. */
    public Map<UUID, String> usernames(Collection<UUID> staffMemberIds) {
        return staff.usernamesOf(staffMemberIds);
    }

    private static ActiveStaffMember toActiveStaffMember(StaffMember staffMember) {
        return new ActiveStaffMember(
                staffMember.id(), staffMember.role(), staffMember.clinicId().orElse(null), staffMember.savedVersion());
    }
}
