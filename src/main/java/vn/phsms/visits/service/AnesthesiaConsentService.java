package vn.phsms.visits.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.phsms.shared.Actor;
import vn.phsms.shared.DomainException;
import vn.phsms.shared.PhotoStorage;
import vn.phsms.shared.PhotoType;
import vn.phsms.shared.PhotoUpload;
import vn.phsms.staff.StaffFacade;
import vn.phsms.visits.entity.AnesthesiaConsent;
import vn.phsms.visits.repository.AnesthesiaConsentRepository;

/**
 * The Anesthesia Consents of Visits, as the staff of their Clinic record them, and as staff of every Clinic and Admins
 * read them. No transaction is open while object storage is asked for a photo, because it may be slow to answer.
 */
@Service
public class AnesthesiaConsentService {

    private static final Logger log = LoggerFactory.getLogger(AnesthesiaConsentService.class);

    private final VisitService visits;
    private final AnesthesiaConsentRepository anesthesiaConsents;
    private final StaffFacade staff;
    private final PhotoStorage storage;
    private final TransactionTemplate transaction;
    private final Clock clock;

    AnesthesiaConsentService(
            VisitService visits,
            AnesthesiaConsentRepository anesthesiaConsents,
            StaffFacade staff,
            PhotoStorage storage,
            PlatformTransactionManager transactionManager,
            Clock clock) {
        this.visits = visits;
        this.anesthesiaConsents = anesthesiaConsents;
        this.staff = staff;
        this.storage = storage;
        this.transaction = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    /**
     * Lets the client upload a photo of this type and size of the paper signed for an open Visit of this staff member's
     * Clinic. Fails with visit-not-found when there is no such Visit or it is at another Clinic, and with
     * visit-not-open once it is completed.
     */
    public PhotoUpload startPhotoUpload(Actor staffMember, UUID visitId, PhotoType type, long sizeBytes) {
        visits.requireOpenAtClinicOf(staffMember, visitId);
        var photoId = UUID.randomUUID();
        return new PhotoUpload(photoId, storage.uploadUrl(keyOf(visitId, photoId), type, sizeBytes));
    }

    /**
     * Records the Anesthesia Consent signed for an open Visit of this staff member's Clinic, in place of the one in
     * force, if any, which is kept. Fails with visit-not-found when there is no such Visit or it is at another Clinic,
     * with visit-not-open once it is completed, with photo-not-uploaded when no photo with this id was uploaded for the
     * Visit, and with signing-time-in-future.
     */
    public ReadableAnesthesiaConsent record(
            Actor staffMember, UUID visitId, String signerName, LocalDateTime signedAt, UUID photoId) {
        visits.requireOpenAtClinicOf(staffMember, visitId);
        var photoKey = keyOf(visitId, photoId);
        if (!storage.contains(photoKey)) {
            throw new DomainException(
                    "photo-not-uploaded",
                    HttpStatus.CONFLICT,
                    "No photo with the id " + photoId + " was uploaded for the Visit " + visitId);
        }
        var recorded = transaction.execute(_ -> replaceInForce(staffMember, visitId, signerName, signedAt, photoKey));
        // The name of the signer is never logged.
        log.info("Staff member {} recorded an Anesthesia Consent at Visit {}", staffMember.id(), visitId);
        return readable(List.of(recorded)).getFirst();
    }

    private AnesthesiaConsent replaceInForce(
            Actor staffMember, UUID visitId, String signerName, LocalDateTime signedAt, String photoKey) {
        var visit = visits.lockAtClinicOf(staffMember, visitId);
        var recorded = visit.recordAnesthesiaConsent(signerName, signedAt, photoKey, staffMember.id(), clock.instant());
        anesthesiaConsents.findByVisitIdAndReplacedAtIsNull(visitId).ifPresent(inForce -> {
            inForce.replaceWith(recorded);
            // Flushed before the new one is inserted, since the database allows one in force for each Visit.
            anesthesiaConsents.saveAndFlush(inForce);
        });
        return anesthesiaConsents.save(recorded);
    }

    /**
     * The Anesthesia Consents of a Visit of any Clinic: the one in force, then those it replaced, latest replaced
     * first. Staff of every Clinic and Admins read them, as the rest of a Pet's history. Fails with visit-not-found.
     */
    public List<ReadableAnesthesiaConsent> listAtVisit(UUID visitId) {
        visits.requireVisit(visitId);
        return readable(anesthesiaConsents.findOfVisit(visitId));
    }

    private List<ReadableAnesthesiaConsent> readable(List<AnesthesiaConsent> found) {
        var usernames = staff.usernames(
                found.stream().map(AnesthesiaConsent::recordedBy).distinct().toList());
        return found.stream()
                .map(consent -> new ReadableAnesthesiaConsent(
                        consent, usernames.get(consent.recordedBy()), storage.readUrl(consent.photoKey())))
                .toList();
    }

    /** Names the Visit, so a photo uploaded for one Visit is never found for another. */
    private static String keyOf(UUID visitId, UUID photoId) {
        return "visits/" + visitId + "/anesthesia-consents/" + photoId;
    }
}
