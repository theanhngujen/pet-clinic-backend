package com.phs.customers.repository;

import com.phs.customers.entity.EarlierMicrochipNumber;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EarlierMicrochipNumberRepository extends JpaRepository<EarlierMicrochipNumber, UUID> {

    /** The earlier Microchip numbers of this Pet, latest replaced first. */
    List<EarlierMicrochipNumber> findByPetIdOrderByReplacedAtDescId(UUID petId);
}
