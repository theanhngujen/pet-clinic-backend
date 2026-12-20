package vn.phsms.staff.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.shared.Role;
import vn.phsms.staff.entity.StaffMember;

public interface StaffMemberRepository extends JpaRepository<StaffMember, UUID> {

    /** Finds a staff member by an already normalized username. */
    Optional<StaffMember> findByUsername(String username);

    List<StaffMember> findAllByOrderByUsernameAsc();

    /** The active staff members of this Clinic with this role, ordered by username. */
    List<StaffMember> findByClinicIdAndRoleAndActiveTrueOrderByUsernameAsc(UUID clinicId, Role role);

    /** Whether a staff member has this already normalized username. */
    boolean existsByUsername(String username);

    boolean existsByRole(Role role);
}
