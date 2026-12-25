package vn.phsms.visits.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.catalog.CatalogFacade;
import vn.phsms.clinics.ClinicsFacade;
import vn.phsms.customers.CustomersFacade;
import vn.phsms.shared.Actor;
import vn.phsms.shared.ClinicTime;
import vn.phsms.shared.DomainException;
import vn.phsms.staff.StaffFacade;
import vn.phsms.visits.VisitCompleted;
import vn.phsms.visits.VisitToInvoice;
import vn.phsms.visits.entity.Addendum;
import vn.phsms.visits.entity.MedicalRecord;
import vn.phsms.visits.entity.PrescribedMedicine;
import vn.phsms.visits.entity.Surgery;
import vn.phsms.visits.entity.Visit;
import vn.phsms.visits.entity.VisitState;
import vn.phsms.visits.entity.WithoutAnesthesiaConsent;
import vn.phsms.visits.repository.AnesthesiaConsentRepository;
import vn.phsms.visits.repository.PrescribedMedicineRepository;
import vn.phsms.visits.repository.ServicePerformedRepository;
import vn.phsms.visits.repository.SurgeryRepository;
import vn.phsms.visits.repository.VisitRepository;

/**
 * Visits, as the staff of their Clinic reach them and Admins read them, and the history of a Pet, as staff of every
 * Clinic and Admins read it.
 */
@Service
public class VisitService {

    private static final Logger log = LoggerFactory.getLogger(VisitService.class);

    private final VisitRepository visits;
    private final ServicePerformedRepository servicesPerformed;
    private final PrescribedMedicineRepository prescribedMedicines;
    private final AnesthesiaConsentRepository anesthesiaConsents;
    private final SurgeryRepository surgeries;
    private final CatalogFacade catalog;
    private final ClinicsFacade clinics;
    private final CustomersFacade customers;
    private final StaffFacade staff;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    VisitService(
            VisitRepository visits,
            ServicePerformedRepository servicesPerformed,
            PrescribedMedicineRepository prescribedMedicines,
            AnesthesiaConsentRepository anesthesiaConsents,
            SurgeryRepository surgeries,
            CatalogFacade catalog,
            ClinicsFacade clinics,
            CustomersFacade customers,
            StaffFacade staff,
            ApplicationEventPublisher events,
            Clock clock) {
        this.visits = visits;
        this.servicesPerformed = servicesPerformed;
        this.prescribedMedicines = prescribedMedicines;
        this.anesthesiaConsents = anesthesiaConsents;
        this.surgeries = surgeries;
        this.catalog = catalog;
        this.clinics = clinics;
        this.customers = customers;
        this.staff = staff;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Starts a walk-in or an Emergency Visit at this staff member's Clinic for a Pet of any Customer, whatever the
     * Opening Hours. Fails with not-your-clinic when the Clinic is another one, with pet-not-found, pet-not-active, and
     * with veterinarian-not-found unless the Veterinarian works at the Clinic.
     */
    @Transactional
    public NamedVisit startWithoutAppointment(
            Actor staffMember, UUID clinicId, UUID petId, UUID veterinarianId, boolean emergency) {
        staffMember.requireClinic(clinicId);
        var visit = start(null, clinicId, petId, veterinarianId, emergency);
        log.info("Staff member {} started Visit {} without an Appointment", staffMember.id(), visit.id());
        return withNames(List.of(visit)).getFirst();
    }

    /**
     * Starts the Visit of an Appointment that is checked in at this Clinic, for its Pet. Fails with pet-not-found,
     * pet-not-active, and with veterinarian-not-found unless the Veterinarian works at the Clinic.
     */
    @Transactional
    public Visit startAtCheckIn(UUID appointmentId, UUID clinicId, UUID petId, UUID veterinarianId) {
        var visit = start(appointmentId, clinicId, petId, veterinarianId, false);
        log.info("The check-in of Appointment {} started Visit {}", appointmentId, visit.id());
        return visit;
    }

    /**
     * Records the weight of the Pet at a Visit of this staff member's Clinic, if {@code expectedVersion} is still the
     * version of the Visit, and prices the Services performed that are priced by Weight Tiers again for that weight.
     * Fails with visit-not-found when there is none or it is at another Clinic, and with visit-not-open once it is
     * completed.
     */
    @Transactional
    public NamedVisit recordWeight(Actor staffMember, UUID id, BigDecimal weightKg, long expectedVersion) {
        // Locked, so a Service priced by Weight Tiers is not added at the old weight meanwhile.
        var visit = lockAtClinicOf(staffMember, id);
        visit.recordWeight(weightKg, expectedVersion);
        var recordedKg = visit.weightKg().orElseThrow();
        for (var performed : servicesPerformed.findByVisitIdAndRemovedAtIsNullOrderByAddedAtAscIdAsc(id)) {
            if (performed.pricedByWeight()) {
                visit.repriceForWeight(performed, catalog.priceForWeight(performed.serviceId(), recordedKg));
            }
        }
        // Flushed now, so the returned Visit carries its new version.
        var recorded = visits.saveAndFlush(visit);
        log.info("Staff member {} recorded the weight at Visit {}", staffMember.id(), id);
        return withNames(List.of(recorded)).getFirst();
    }

    /**
     * Writes the Medical Record of a Visit of this Veterinarian's Clinic, if {@code expectedVersion} is still the
     * version of the Visit. Fails with visit-not-found when there is none or it is at another Clinic, with
     * not-assigned-veterinarian unless the Veterinarian is assigned to it, and with medical-record-locked once it is
     * completed.
     */
    @Transactional
    public NamedVisit writeMedicalRecord(
            Actor veterinarian, UUID id, MedicalRecord medicalRecord, long expectedVersion) {
        var visit = getAtClinicOf(veterinarian, id);
        visit.writeMedicalRecord(veterinarian.id(), medicalRecord, expectedVersion);
        // Flushed now, so the returned Visit carries its new version.
        var written = visits.saveAndFlush(visit);
        // The Medical Record itself is never logged: it is clinical content.
        log.info("Veterinarian {} wrote the Medical Record of Visit {}", veterinarian.id(), id);
        return withNames(List.of(written)).getFirst();
    }

    /**
     * Records the decision of this Veterinarian that an open Visit of their Clinic goes on without an Anesthesia
     * Consent, for this reason, so that Surgeries and Services that require anesthesia are accepted from then on. Fails
     * with visit-not-found when there is no such Visit or it is at another Clinic, with visit-not-open once it is
     * completed, with already-going-on-without-anesthesia-consent when it was decided before, and with
     * anesthesia-consent-in-force when the Visit has one.
     */
    @Transactional
    public NamedVisit goOnWithoutAnesthesiaConsent(Actor veterinarian, UUID id, String reason) {
        // Locked, so neither an Anesthesia Consent nor another decision is recorded meanwhile.
        var visit = lockAtClinicOf(veterinarian, id);
        var consentInForce = anesthesiaConsents.existsByVisitIdAndReplacedAtIsNull(id);
        visit.goOnWithoutAnesthesiaConsent(consentInForce, reason, veterinarian.id(), clock.instant());
        // Flushed now, so the returned Visit carries its new version.
        var decided = visits.saveAndFlush(visit);
        // The reason is never logged: it may be clinical content.
        log.info("Veterinarian {} decided that Visit {} goes on without an Anesthesia Consent", veterinarian.id(), id);
        return withNames(List.of(decided)).getFirst();
    }

    /**
     * Adds an Addendum by this Veterinarian to the locked Medical Record of a Visit of their Clinic. Fails with
     * visit-not-found when there is none or it is at another Clinic, and with medical-record-not-locked while it is
     * open.
     */
    @Transactional
    public NamedVisit addAddendum(Actor veterinarian, UUID id, String text) {
        // Locked, so Addenda added at the same time follow each other instead of one failing.
        var visit = lockAtClinicOf(veterinarian, id);
        visit.addAddendum(veterinarian.id(), text, clock.instant());
        var added = visits.saveAndFlush(visit);
        // The Addendum itself is never logged: it is clinical content.
        log.info("Veterinarian {} added an Addendum to the Medical Record of Visit {}", veterinarian.id(), id);
        return withNames(List.of(added)).getFirst();
    }

    /**
     * Completes a Visit of this staff member's Clinic and publishes {@link VisitCompleted}. Fails with visit-not-found
     * when there is none or it is at another Clinic, with visit-not-open when it is completed already, with
     * weight-not-recorded, and with surgery-not-finished while one of its Surgeries is unfinished.
     */
    @Transactional
    public NamedVisit complete(Actor staffMember, UUID id) {
        // Locked, so no Surgery is started after the check for unfinished ones.
        var visit = lockAtClinicOf(staffMember, id);
        visit.complete(surgeries.existsByVisitIdAndFinishedAtIsNull(id), clock.instant());
        var completed = visits.saveAndFlush(visit);
        events.publishEvent(new VisitCompleted(id, completed.appointmentId().orElse(null)));
        log.info("Staff member {} completed Visit {}", staffMember.id(), id);
        return withNames(List.of(completed)).getFirst();
    }

    /**
     * The open Visits of a Clinic, earliest started first, for its staff and Admins. Fails as
     * {@link ClinicsFacade#requireReadableBy} does.
     */
    @Transactional(readOnly = true)
    public List<NamedVisit> openAtClinic(Actor reader, UUID clinicId) {
        clinics.requireReadableBy(reader, clinicId);
        return withNames(visits.findByClinicIdAndStateOrderByStartedAtAscIdAsc(clinicId, VisitState.OPEN));
    }

    /**
     * The Visits of a Clinic that started on this date, open and completed, earliest started first, for its staff and
     * Admins. Fails as {@link ClinicsFacade#requireReadableBy} does.
     */
    @Transactional(readOnly = true)
    public List<NamedVisit> onDateAtClinic(Actor reader, UUID clinicId, LocalDate date) {
        clinics.requireReadableBy(reader, clinicId);
        return withNames(visits.findAtClinicStartedWithin(
                clinicId, ClinicTime.startOf(date), ClinicTime.startOf(date.plusDays(1))));
    }

    /**
     * The Visits of this Pet at every Clinic, latest started first: staff of every Clinic and Admins read a Pet's
     * history. Fails with pet-not-found when there is no such Pet.
     */
    @Transactional(readOnly = true)
    public List<NamedVisit> ofPet(UUID petId) {
        customers.requirePet(petId);
        return withNames(visits.findWithAddendaByPetIdOrderByStartedAtDescIdDesc(petId));
    }

    /**
     * What the Invoice of this completed Visit charges, whatever its Clinic. Fails with visit-not-found when there is
     * no such Visit.
     */
    @Transactional(readOnly = true)
    public VisitToInvoice toInvoice(UUID id) {
        var visit = visits.findById(id).orElseThrow(() -> visitNotFound(id));
        return new VisitToInvoice(
                visit.clinicId(),
                visit.customerId(),
                visit.petId(),
                servicesPerformed.findByVisitIdAndRemovedAtIsNullOrderByAddedAtAscIdAsc(id).stream()
                        .map(performed -> new VisitToInvoice.PerformedService(
                                performed.id(),
                                performed.serviceName(),
                                performed.price(),
                                performed.priceOverrideReason().orElse(null)))
                        .toList(),
                prescribedMedicines.findByVisitIdOrderByPrescribedAtAscIdAsc(id).stream()
                        .map(prescribed -> new VisitToInvoice.DispensedMedicine(
                                prescribed.id(),
                                prescribed.medicineName(),
                                prescribed.quantity(),
                                prescribed.unitPrice()))
                        .toList());
    }

    /** Saves a new Visit of an active Pet, assigned to a Veterinarian who works at the Clinic. */
    private Visit start(
            @Nullable UUID appointmentId, UUID clinicId, UUID petId, UUID veterinarianId, boolean emergency) {
        var customerId = customers.customerOfActivePet(petId);
        staff.requireVeterinarianOf(clinicId, veterinarianId);
        return visits.saveAndFlush(
                Visit.start(appointmentId, customerId, petId, clinicId, veterinarianId, emergency, clock.instant()));
    }

    /** Checks that there is a Visit with this id, whatever its Clinic; fails with visit-not-found otherwise. */
    @Transactional(readOnly = true)
    public void requireVisit(UUID id) {
        if (!visits.existsById(id)) {
            throw visitNotFound(id);
        }
    }

    /**
     * Checks that this actor may read the Visit with this id: it fails with visit-not-found when there is none, and for
     * staff of another Clinic than the Visit's.
     */
    void requireReadableBy(Actor reader, UUID id) {
        visits.findById(id)
                .filter(visit -> reader.mayReadRecordsOf(visit.clinicId()))
                .orElseThrow(() -> visitNotFound(id));
    }

    /**
     * The Visit with this id, to change it; fails with visit-not-found when there is none or it is at another Clinic.
     */
    private Visit getAtClinicOf(Actor staffMember, UUID id) {
        return atClinicOf(staffMember, id, visits.findById(id));
    }

    /**
     * Checks that something may be added to this Visit now: it fails as {@link #getAtClinicOf} does, and with
     * visit-not-open once the Visit is completed. {@link #lockAtClinicOf} keeps it open while it is added.
     */
    void requireOpenAtClinicOf(Actor staffMember, UUID id) {
        getAtClinicOf(staffMember, id).requireOpen();
    }

    /**
     * As {@link #getAtClinicOf}, and locks the Visit until the transaction ends, so it cannot be completed while
     * something is added to it or removed from it.
     */
    Visit lockAtClinicOf(Actor staffMember, UUID id) {
        return atClinicOf(staffMember, id, visits.findLockedById(id));
    }

    private static Visit atClinicOf(Actor staffMember, UUID id, Optional<Visit> found) {
        return found.filter(visit -> visit.clinicId().equals(staffMember.clinicId()))
                .orElseThrow(() -> visitNotFound(id));
    }

    private static DomainException visitNotFound(UUID id) {
        return new DomainException("visit-not-found", HttpStatus.NOT_FOUND, "No Visit has the id " + id);
    }

    /**
     * These Visits with their Prescriptions, Surgeries and names. Reads their Addenda, so they stay readable
     * afterwards.
     */
    private List<NamedVisit> withNames(List<Visit> found) {
        var visitIds = found.stream().map(Visit::id).toList();
        var surgeriesByVisit = surgeries.findByVisitIdInOrderByStartedAtAscIdAsc(visitIds).stream()
                .collect(Collectors.groupingBy(Surgery::visitId));
        var customerNames =
                customers.customerNames(found.stream().map(Visit::customerId).toList());
        var petNames = customers.petNames(found.stream().map(Visit::petId).toList());
        var clinicNames =
                clinics.clinicNames(found.stream().map(Visit::clinicId).collect(Collectors.toSet()));
        var usernames = staff.usernames(found.stream()
                .flatMap(visit -> Stream.of(
                                Stream.of(visit.veterinarianId()),
                                visit.addenda().stream().map(Addendum::authorId),
                                visit.withoutAnesthesiaConsent().map(WithoutAnesthesiaConsent::decidedBy).stream(),
                                surgeriesByVisit.getOrDefault(visit.id(), List.of()).stream()
                                        .flatMap(Surgery::veterinarianIds))
                        .flatMap(staffMemberIds -> staffMemberIds))
                .collect(Collectors.toSet()));
        var medicinesByVisit = prescribedMedicines.findByVisitIdInOrderByPrescribedAtAscIdAsc(visitIds).stream()
                .collect(Collectors.groupingBy(PrescribedMedicine::visitId));
        return found.stream()
                .map(visit -> new NamedVisit(
                        visit,
                        medicinesByVisit.getOrDefault(visit.id(), List.of()),
                        surgeriesByVisit.getOrDefault(visit.id(), List.of()).stream()
                                .map(surgery -> NamedSurgery.of(surgery, usernames))
                                .toList(),
                        customerNames.get(visit.customerId()),
                        petNames.get(visit.petId()),
                        clinicNames.get(visit.clinicId()),
                        usernames))
                .toList();
    }
}
