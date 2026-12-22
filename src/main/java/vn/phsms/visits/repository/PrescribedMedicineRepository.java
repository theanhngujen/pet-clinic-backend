package vn.phsms.visits.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.visits.entity.PrescribedMedicine;

public interface PrescribedMedicineRepository extends JpaRepository<PrescribedMedicine, UUID> {

    /** The Prescription of this Visit, in the order it was written. */
    List<PrescribedMedicine> findByVisitIdOrderByPrescribedAtAscIdAsc(UUID visitId);

    /** The Prescriptions of these Visits, each in the order it was written. */
    List<PrescribedMedicine> findByVisitIdInOrderByPrescribedAtAscIdAsc(Collection<UUID> visitIds);
}
