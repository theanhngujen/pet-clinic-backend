package vn.phsms.catalog.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.catalog.entity.Vaccine;

public interface VaccineRepository extends JpaRepository<Vaccine, UUID> {

    List<Vaccine> findAllByOrderByNameAscIdAsc();
}
