package vn.phsms.clinics.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.clinics.entity.Clinic;

public interface ClinicRepository extends JpaRepository<Clinic, UUID> {

    List<Clinic> findAllByOrderByNameAscIdAsc();

    List<Clinic> findAllByActiveTrueOrderByNameAscIdAsc();

    /** The Clinic with its Opening Hours loaded, so they stay readable once the transaction ends. */
    @EntityGraph(attributePaths = "openingHours")
    Optional<Clinic> findWithOpeningHoursById(UUID id);

    /** The Clinic with its Slot Capacities loaded, so they stay readable once the transaction ends. */
    @EntityGraph(attributePaths = "slotCapacities")
    Optional<Clinic> findWithSlotCapacitiesById(UUID id);
}
