package vn.phsms.visits.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import vn.phsms.visits.entity.AnesthesiaConsent;

public interface AnesthesiaConsentRepository extends JpaRepository<AnesthesiaConsent, UUID> {

    /** The Anesthesia Consent in force for this Visit, if any. */
    Optional<AnesthesiaConsent> findByVisitIdAndReplacedAtIsNull(UUID visitId);

    /** Whether this Visit has an Anesthesia Consent in force. */
    boolean existsByVisitIdAndReplacedAtIsNull(UUID visitId);

    /** The Anesthesia Consents of this Visit: the one in force, then those it replaced, latest replaced first. */
    @Query("""
            select consent from AnesthesiaConsent consent
            where consent.visitId = :visitId
            order by consent.replacedAt desc nulls first, consent.recordedAt desc, consent.id
            """)
    List<AnesthesiaConsent> findOfVisit(UUID visitId);
}
