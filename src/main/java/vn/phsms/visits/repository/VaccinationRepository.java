package vn.phsms.visits.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.visits.entity.Vaccination;

public interface VaccinationRepository extends JpaRepository<Vaccination, UUID> {

    /** The Vaccination Record of this Pet at every Clinic, latest first. */
    List<Vaccination> findByPetIdOrderByVaccinatedAtDescIdDesc(UUID petId);
}
