package vn.phsms.visits.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.visits.entity.Surgery;

public interface SurgeryRepository extends JpaRepository<Surgery, UUID> {

    /** The Surgery with this id, if it is of this Visit. */
    Optional<Surgery> findByIdAndVisitId(UUID id, UUID visitId);

    /** Whether a Surgery of this Visit was started and not finished. */
    boolean existsByVisitIdAndFinishedAtIsNull(UUID visitId);

    /** The Surgeries of these Visits, in the order they were started. */
    List<Surgery> findByVisitIdInOrderByStartedAtAscIdAsc(Collection<UUID> visitIds);
}
