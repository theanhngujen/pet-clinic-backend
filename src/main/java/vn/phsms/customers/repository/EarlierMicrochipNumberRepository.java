package vn.phsms.customers.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.customers.entity.EarlierMicrochipNumber;

public interface EarlierMicrochipNumberRepository extends JpaRepository<EarlierMicrochipNumber, UUID> {

    /** The earlier Microchip numbers of this Pet, latest replaced first. */
    List<EarlierMicrochipNumber> findByPetIdOrderByReplacedAtDescId(UUID petId);
}
