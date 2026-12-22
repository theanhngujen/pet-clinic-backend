package vn.phsms.visits.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.visits.entity.ServicePerformed;

public interface ServicePerformedRepository extends JpaRepository<ServicePerformed, UUID> {

    /** The Services performed at this Visit, in the order they were added. */
    List<ServicePerformed> findByVisitIdOrderByAddedAtAscIdAsc(UUID visitId);

    /** The Services performed at these Visits, in the order they were added. */
    List<ServicePerformed> findByVisitIdInOrderByAddedAtAscIdAsc(Collection<UUID> visitIds);
}
