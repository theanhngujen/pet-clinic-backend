package vn.phsms.clinics.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.clinics.entity.ClosureDay;

public interface ClosureDayRepository extends JpaRepository<ClosureDay, UUID> {

    List<ClosureDay> findAllByClinicIdOrderByDateAsc(UUID clinicId);

    Optional<ClosureDay> findByClinicIdAndDate(UUID clinicId, LocalDate date);

    boolean existsByClinicIdAndDate(UUID clinicId, LocalDate date);
}
