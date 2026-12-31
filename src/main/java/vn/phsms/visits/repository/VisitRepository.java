package vn.phsms.visits.repository;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import vn.phsms.visits.entity.Visit;
import vn.phsms.visits.entity.VisitState;

public interface VisitRepository extends JpaRepository<Visit, UUID> {

    /**
     * The Visit with this id, locked until the transaction ends, so it cannot be completed while something is added to
     * it or removed from it: a completion that came first is seen, and one that comes later waits.
     *
     * <p>Without its Addenda, Anesthesia Consents and Surgeries: joined here, they would be those from before the wait
     * for the lock. Read afterwards, they include the ones added meanwhile.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Visit> findLockedById(UUID id);

    /** The Pet's Visits at every Clinic, latest started first. */
    List<Visit> findByPetIdOrderByStartedAtDescIdDesc(UUID petId);

    /** As {@link #findByPetIdOrderByStartedAtDescIdDesc}, with their Addenda loaded. */
    @EntityGraph(attributePaths = "addenda")
    List<Visit> findWithAddendaByPetIdOrderByStartedAtDescIdDesc(UUID petId);

    /** The Pet's Visits in this state at every Clinic, latest started first. */
    List<Visit> findByPetIdAndStateOrderByStartedAtDescIdDesc(UUID petId, VisitState state);

    /** The Clinic's Visits in this state, earliest started first, with their Addenda loaded. */
    @EntityGraph(attributePaths = "addenda")
    List<Visit> findByClinicIdAndStateOrderByStartedAtAscIdAsc(UUID clinicId, VisitState state);

    /**
     * The Clinic's Visits in every state that started from {@code from} until before {@code until}, earliest started
     * first, with their Addenda loaded.
     */
    @EntityGraph(attributePaths = "addenda")
    @Query("""
            select visit from Visit visit
            where visit.clinicId = :clinicId
              and visit.startedAt >= :from
              and visit.startedAt < :until
            order by visit.startedAt, visit.id
            """)
    List<Visit> findAtClinicStartedWithin(UUID clinicId, Instant from, Instant until);
}
