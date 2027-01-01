package com.phs.catalog.repository;

import com.phs.catalog.entity.Vaccine;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VaccineRepository extends JpaRepository<Vaccine, UUID> {

    List<Vaccine> findAllByOrderByNameAscIdAsc();
}
