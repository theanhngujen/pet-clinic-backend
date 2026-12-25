package vn.phsms.visits.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.visits.entity.ServicePerformed;

/** Services removed from their Visit stay in the table, so every query declared here leaves them out. */
public interface ServicePerformedRepository extends JpaRepository<ServicePerformed, UUID> {

    /** The Services performed at this Visit, in the order they were added. */
    List<ServicePerformed> findByVisitIdAndRemovedAtIsNullOrderByAddedAtAscIdAsc(UUID visitId);

    /** The Service performed with this id, if it is at this Visit. */
    Optional<ServicePerformed> findByIdAndVisitIdAndRemovedAtIsNull(UUID id, UUID visitId);

    /** The Services performed at these Visits, in the order they were added. */
    List<ServicePerformed> findByVisitIdInAndRemovedAtIsNullOrderByAddedAtAscIdAsc(Collection<UUID> visitIds);
}
