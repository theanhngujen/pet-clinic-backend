package com.phs.clinics.repository;

import com.phs.clinics.entity.ClosureDay;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClosureDayRepository extends JpaRepository<ClosureDay, UUID> {

    List<ClosureDay> findAllByClinicIdOrderByDateAsc(UUID clinicId);

    Optional<ClosureDay> findByClinicIdAndDate(UUID clinicId, LocalDate date);

    boolean existsByClinicIdAndDate(UUID clinicId, LocalDate date);
}
