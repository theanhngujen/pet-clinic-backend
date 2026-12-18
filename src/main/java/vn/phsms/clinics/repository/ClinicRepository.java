package vn.phsms.clinics.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.clinics.entity.Clinic;

public interface ClinicRepository extends JpaRepository<Clinic, UUID> {

    List<Clinic> findAllByOrderByNameAscIdAsc();
}
