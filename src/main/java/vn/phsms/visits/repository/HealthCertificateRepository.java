package vn.phsms.visits.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import vn.phsms.visits.entity.HealthCertificate;

public interface HealthCertificateRepository extends JpaRepository<HealthCertificate, UUID> {

    /** The Health Certificates of this Pet at every Clinic, latest issued first, with their Vaccinations loaded. */
    @EntityGraph(attributePaths = "vaccinations")
    List<HealthCertificate> findByPetIdOrderByIssuedAtDescIdDesc(UUID petId);

    /** The Health Certificate with this id, if it was issued at this Visit, with its Vaccinations loaded. */
    @EntityGraph(attributePaths = "vaccinations")
    Optional<HealthCertificate> findByIdAndVisitId(UUID id, UUID visitId);

    /** A serial number no other Health Certificate of the chain has, larger than those drawn before. */
    @Query(value = "select nextval('visits.health_certificate_number_seq')", nativeQuery = true)
    long nextSerialNumber();
}
