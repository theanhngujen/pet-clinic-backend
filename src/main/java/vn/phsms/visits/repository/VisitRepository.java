package vn.phsms.visits.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.visits.entity.Visit;
import vn.phsms.visits.entity.VisitState;

public interface VisitRepository extends JpaRepository<Visit, UUID> {

    /** The Visit with its Addenda loaded, so they stay readable once the transaction ends. */
    @EntityGraph(attributePaths = "addenda")
    Optional<Visit> findWithAddendaById(UUID id);

    /** The Pet's Visits at every Clinic, latest started first, with their Addenda loaded. */
    @EntityGraph(attributePaths = "addenda")
    List<Visit> findByPetIdOrderByStartedAtDescIdDesc(UUID petId);

    /** The Pet's Visits in this state at every Clinic, latest started first, with their Addenda loaded. */
    @EntityGraph(attributePaths = "addenda")
    List<Visit> findByPetIdAndStateOrderByStartedAtDescIdDesc(UUID petId, VisitState state);

    /** The Clinic's Visits in this state, earliest started first, with their Addenda loaded. */
    @EntityGraph(attributePaths = "addenda")
    List<Visit> findByClinicIdAndStateOrderByStartedAtAscIdAsc(UUID clinicId, VisitState state);
}
