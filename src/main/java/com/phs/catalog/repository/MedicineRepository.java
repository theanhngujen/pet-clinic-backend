package com.phs.catalog.repository;

import com.phs.catalog.entity.Medicine;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MedicineRepository extends JpaRepository<Medicine, UUID> {

    List<Medicine> findAllByOrderByNameAscIdAsc();
}
