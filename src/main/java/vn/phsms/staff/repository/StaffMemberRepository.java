package vn.phsms.staff.repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import vn.phsms.shared.Role;
import vn.phsms.staff.entity.StaffMember;

public interface StaffMemberRepository extends JpaRepository<StaffMember, UUID> {

    /** The staff member with this id, whom no other transaction reads locked or changes until this one ends. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<StaffMember> findLockedById(UUID id);

    /** The staff member with this id, whom no other transaction changes until this one ends. Several may hold them. */
    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<StaffMember> findHeldById(UUID id);

    /** Finds a staff member by an already normalized username. */
    Optional<StaffMember> findByUsername(String username);

    List<StaffMember> findAllByOrderByUsernameAsc();

    /** The active staff members of this Clinic with this role, ordered by username. */
    List<StaffMember> findByClinicIdAndRoleAndActiveTrueOrderByUsernameAsc(UUID clinicId, Role role);

    /** Whether a staff member has this already normalized username. */
    boolean existsByUsername(String username);

    boolean existsByRole(Role role);

    /** The staff member with this role who was created first, locked as by {@link #findLockedById}. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<StaffMember> findFirstByRoleOrderByCreatedAtAsc(Role role);
}
