package vn.phsms.customers.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import vn.phsms.customers.entity.Pet;
import vn.phsms.customers.entity.PetStatus;

public interface PetRepository extends JpaRepository<Pet, UUID> {

    /** The Customer's Pets in this status, oldest added first. */
    List<Pet> findByCustomerIdAndStatusOrderByCreatedAt(UUID customerId, PetStatus status);

    /** Whether the Customer has or ever had a Pet: Pets are never deleted. */
    boolean existsByCustomerId(UUID customerId);

    /** The Pets whose Microchip has this number now: the active one, if any, then the others, latest added first. */
    @Query("""
            select pet from Pet pet
            where pet.microchip.number = :microchipNumber
            order by case when pet.status = ACTIVE then 0 else 1 end, pet.createdAt desc, pet.id
            """)
    List<Pet> findByMicrochipNumber(String microchipNumber);

    /** Whether another Pet than the one with this id has the Microchip with this number and is in this status. */
    boolean existsByMicrochipNumberAndStatusAndIdNot(String microchipNumber, PetStatus status, UUID id);

    /** Those of these Pets that are in this status. */
    List<Pet> findByIdInAndStatus(Collection<UUID> ids, PetStatus status);
}
