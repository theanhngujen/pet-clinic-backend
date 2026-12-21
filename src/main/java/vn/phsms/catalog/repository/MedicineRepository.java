package vn.phsms.catalog.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.catalog.entity.Medicine;

public interface MedicineRepository extends JpaRepository<Medicine, UUID> {

    List<Medicine> findAllByOrderByNameAscIdAsc();
}
