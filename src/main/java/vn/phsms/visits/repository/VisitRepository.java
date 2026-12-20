package vn.phsms.visits.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.visits.entity.Visit;
import vn.phsms.visits.entity.VisitState;

public interface VisitRepository extends JpaRepository<Visit, UUID> {

    /** The Clinic's Visits in this state, earliest started first. */
    List<Visit> findByClinicIdAndStateOrderByStartedAtAscIdAsc(UUID clinicId, VisitState state);
}
