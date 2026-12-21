package vn.phsms.catalog.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.catalog.entity.Service;

/** Loads every Service with its Weight Tiers, which each answer about a Service shows. */
public interface ServiceRepository extends JpaRepository<Service, UUID> {

    @Override
    @EntityGraph(attributePaths = "weightTiers")
    Optional<Service> findById(UUID id);

    @EntityGraph(attributePaths = "weightTiers")
    List<Service> findAllByOrderByNameAscIdAsc();
}
