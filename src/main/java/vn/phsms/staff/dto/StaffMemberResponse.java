package vn.phsms.staff.dto;

import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.shared.Role;
import vn.phsms.staff.entity.StaffMember;

/**
 * A staff member as the API shows them; {@code clinicId} is null for an Admin and {@code active} false once they are
 * deactivated. A move to another Clinic sends back the {@code version} it is based on. Never carries the password.
 */
public record StaffMemberResponse(
        UUID id, String username, Role role, @Nullable UUID clinicId, boolean active, long version) {

    public static StaffMemberResponse of(StaffMember staffMember) {
        return new StaffMemberResponse(
                staffMember.id(),
                staffMember.username(),
                staffMember.role(),
                staffMember.clinicId().orElse(null),
                staffMember.active(),
                staffMember.savedVersion());
    }
}
