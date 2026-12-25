package vn.phsms.visits.service;

import java.time.Clock;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.shared.Actor;
import vn.phsms.shared.DomainException;
import vn.phsms.staff.StaffFacade;
import vn.phsms.visits.entity.Surgery;
import vn.phsms.visits.entity.SurgeryTexts;
import vn.phsms.visits.entity.Visit;
import vn.phsms.visits.repository.AnesthesiaConsentRepository;
import vn.phsms.visits.repository.SurgeryRepository;

/** The Surgeries of the Visits of a Clinic, as its Veterinarians record them. Their texts are never logged. */
@Service
public class SurgeryService {

    private static final Logger log = LoggerFactory.getLogger(SurgeryService.class);

    private final VisitService visits;
    private final SurgeryRepository surgeries;
    private final AnesthesiaConsentRepository anesthesiaConsents;
    private final StaffFacade staff;
    private final Clock clock;

    SurgeryService(
            VisitService visits,
            SurgeryRepository surgeries,
            AnesthesiaConsentRepository anesthesiaConsents,
            StaffFacade staff,
            Clock clock) {
        this.visits = visits;
        this.surgeries = surgeries;
        this.anesthesiaConsents = anesthesiaConsents;
        this.staff = staff;
        this.clock = clock;
    }

    /**
     * Starts a Surgery now at an open Visit of this Veterinarian's Clinic, whoever is assigned to it, with this
     * Veterinarian as the surgeon. Fails as {@link VisitService#lockAtClinicOf} and {@link Visit#startSurgery} do.
     */
    @Transactional
    public NamedSurgery start(Actor veterinarian, UUID visitId) {
        var visit = visits.lockAtClinicOf(veterinarian, visitId);
        var consentInForce = anesthesiaConsents.existsByVisitIdAndReplacedAtIsNull(visitId);
        var started = surgeries.saveAndFlush(visit.startSurgery(consentInForce, veterinarian.id(), clock.instant()));
        log.info("Veterinarian {} started Surgery {} at Visit {}", veterinarian.id(), started.id(), visitId);
        return withNames(started);
    }

    /**
     * Finishes a Surgery now with these texts, at an open Visit of this Veterinarian's Clinic. Fails as
     * {@link VisitService#lockAtClinicOf} does, with surgery-not-found when the Visit has no such Surgery, and as
     * {@link Visit#finishSurgery} does. A surgeon who was deactivated or moved to another Clinic no longer works at the
     * Clinic.
     */
    @Transactional
    public NamedSurgery finish(Actor veterinarian, UUID visitId, UUID surgeryId, SurgeryTexts texts) {
        var visit = visits.lockAtClinicOf(veterinarian, visitId);
        var surgery = getAtVisit(visitId, surgeryId);
        visit.finishSurgery(surgery, texts, veterinarian.id(), surgeonWorksAtClinicOf(visit, surgery), clock.instant());
        // Flushed now, so the returned Surgery carries its new version.
        var finished = surgeries.saveAndFlush(surgery);
        log.info("Veterinarian {} finished Surgery {} at Visit {}", veterinarian.id(), surgeryId, visitId);
        return withNames(finished);
    }

    /**
     * Replaces the texts of a finished Surgery at an open Visit of this Veterinarian's Clinic, if
     * {@code expectedVersion} is still the version of the Surgery. Fails as {@link VisitService#lockAtClinicOf} does,
     * with surgery-not-found when the Visit has no such Surgery, and as {@link Visit#editSurgery} does.
     */
    @Transactional
    public NamedSurgery edit(
            Actor veterinarian, UUID visitId, UUID surgeryId, SurgeryTexts texts, long expectedVersion) {
        var visit = visits.lockAtClinicOf(veterinarian, visitId);
        var surgery = getAtVisit(visitId, surgeryId);
        visit.editSurgery(surgery, texts, veterinarian.id(), surgeonWorksAtClinicOf(visit, surgery), expectedVersion);
        // Flushed now, so the returned Surgery carries its new version.
        var edited = surgeries.saveAndFlush(surgery);
        log.info("Veterinarian {} edited Surgery {} at Visit {}", veterinarian.id(), surgeryId, visitId);
        return withNames(edited);
    }

    private Surgery getAtVisit(UUID visitId, UUID surgeryId) {
        return surgeries
                .findByIdAndVisitId(surgeryId, visitId)
                .orElseThrow(() -> new DomainException(
                        "surgery-not-found",
                        HttpStatus.NOT_FOUND,
                        "The Visit " + visitId + " has no Surgery with the id " + surgeryId));
    }

    private boolean surgeonWorksAtClinicOf(Visit visit, Surgery surgery) {
        return staff.isVeterinarianOf(visit.clinicId(), surgery.surgeonId());
    }

    private NamedSurgery withNames(Surgery surgery) {
        return NamedSurgery.of(
                surgery, staff.usernames(surgery.veterinarianIds().collect(Collectors.toSet())));
    }
}
