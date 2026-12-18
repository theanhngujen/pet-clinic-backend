package vn.phsms.customers.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.customers.entity.Pet;
import vn.phsms.customers.entity.PetStatus;

public interface PetRepository extends JpaRepository<Pet, UUID> {

    /** The Customer's Pets in this status, oldest added first. */
    List<Pet> findByCustomerIdAndStatusOrderByCreatedAt(UUID customerId, PetStatus status);
}
