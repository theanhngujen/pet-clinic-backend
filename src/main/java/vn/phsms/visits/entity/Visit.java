package vn.phsms.visits.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import vn.phsms.catalog.ActiveVaccine;
import vn.phsms.catalog.PricedMedicine;
import vn.phsms.catalog.PricedService;
import vn.phsms.shared.ClinicTime;
import vn.phsms.shared.ConcurrentModificationException;
import vn.phsms.shared.DomainException;
import vn.phsms.shared.Species;

/**
 * One occasion on which a Pet is actually present at a Clinic, where a Veterinarian of that Clinic is assigned to it.
 * It starts at the check-in of an Appointment, or without one for a walk-in or an Emergency Visit.
 */
@Entity
@Table(schema = "visits", name = "visit")
public class Visit {

    /** Weights are kept to 10 grams. */
    private static final int WEIGHT_DECIMALS = 2;

    @Id
    private UUID id;

    @Version
    private @Nullable Long version;

    private @Nullable UUID appointmentId;

    private UUID customerId;

    private UUID petId;

    private UUID clinicId;

    private UUID veterinarianId;

    private boolean emergency;

    @Enumerated(EnumType.STRING)
    private VisitState state;

    private @Nullable BigDecimal weightKg;

    private Instant startedAt;

    private @Nullable Instant completedAt;

    private @Nullable String symptoms;

    private @Nullable String diagnosis;

    private @Nullable String treatmentPlan;

    private @Nullable String internalNote;

    /** Null unless a Veterinarian decided it. */
    @Embedded
    private @Nullable WithoutAnesthesiaConsent withoutAnesthesiaConsent;

    /**
     * In the order they were added. Only ever appended to: the database lets the application insert Addenda but never
     * update or delete them, so replacing this list would fail.
     */
    @ElementCollection
    @CollectionTable(schema = "visits", name = "addendum", joinColumns = @JoinColumn(name = "visit_id"))
    @OrderColumn(name = "position")
    private List<Addendum> addenda = new ArrayList<>();

    /**
     * Only read, by the rules below, and only once the Visit is locked, so none is recorded meanwhile: each is saved by
     * itself. The column has the name of the field that holds the id of the Visit, since Hibernate refuses a second
     * name for it.
     */
    @OneToMany
    @JoinColumn(name = "visitId", insertable = false, updatable = false)
    private List<AnesthesiaConsent> anesthesiaConsents = new ArrayList<>();

    /** As {@link #anesthesiaConsents}. */
    @OneToMany
    @JoinColumn(name = "visitId", insertable = false, updatable = false)
    private List<Surgery> surgeries = new ArrayList<>();

    protected Visit() {
        // For JPA.
    }

    private Visit(
            @Nullable UUID appointmentId,
            UUID customerId,
            UUID petId,
            UUID clinicId,
            UUID veterinarianId,
            boolean emergency,
            Instant startedAt) {
        this.id = UUID.randomUUID();
        this.appointmentId = appointmentId;
        this.customerId = customerId;
        this.petId = petId;
        this.clinicId = clinicId;
        this.veterinarianId = veterinarianId;
        this.emergency = emergency;
        this.state = VisitState.OPEN;
        this.startedAt = startedAt;
    }

    /**
     * A new open Visit, started by the check-in of this Appointment. Without an Appointment it is an Emergency Visit,
     * or otherwise a walk-in.
     */
    public static Visit start(
            @Nullable UUID appointmentId,
            UUID customerId,
            UUID petId,
            UUID clinicId,
            UUID veterinarianId,
            boolean emergency,
            Instant now) {
        return new Visit(appointmentId, customerId, petId, clinicId, veterinarianId, emergency, now);
    }

    /**
     * Records what the Pet weighs, or corrects it, provided the edit is based on the version that is stored; otherwise
     * another change came first and this one fails with concurrent-modification. Fails with visit-not-open once the
     * Visit is completed.
     */
    public void recordWeight(BigDecimal weightKg, long expectedVersion) {
        requireOpen();
        requireVersion(expectedVersion);
        this.weightKg = weightKg.setScale(WEIGHT_DECIMALS, RoundingMode.UNNECESSARY);
    }

    /**
     * Replaces the Medical Record, provided the edit is based on the version that is stored; otherwise another change
     * came first and this one fails with concurrent-modification. Only the assigned Veterinarian writes it: anyone else
     * fails with not-assigned-veterinarian. Fails with medical-record-locked once the Visit is completed: from then on
     * only Addenda can be added.
     */
    public void writeMedicalRecord(UUID writtenBy, MedicalRecord medicalRecord, long expectedVersion) {
        if (!writtenBy.equals(veterinarianId)) {
            throw new DomainException(
                    "not-assigned-veterinarian",
                    HttpStatus.FORBIDDEN,
                    "Only the Veterinarian assigned to Visit " + id + " writes its Medical Record");
        }
        if (state != VisitState.OPEN) {
            throw new DomainException(
                    "medical-record-locked",
                    HttpStatus.CONFLICT,
                    "The Medical Record of Visit " + id + " is locked since the Visit was completed");
        }
        requireVersion(expectedVersion);
        this.symptoms = medicalRecord.symptoms();
        this.diagnosis = medicalRecord.diagnosis();
        this.treatmentPlan = medicalRecord.treatmentPlan();
        this.internalNote = medicalRecord.internalNote();
    }

    /**
     * Adds an Addendum to the locked Medical Record, written by this Veterinarian now. Fails with
     * medical-record-not-locked while the Visit is open: until then the Medical Record itself is written.
     */
    public void addAddendum(UUID authorId, String text, Instant now) {
        if (state == VisitState.OPEN) {
            throw new DomainException(
                    "medical-record-not-locked",
                    HttpStatus.CONFLICT,
                    "The Medical Record of Visit " + id + " takes Addenda only once the Visit is completed");
        }
        addenda.add(new Addendum(authorId, text, now));
    }

    /**
     * Completes it, which locks its Medical Record and its Surgeries. Fails with visit-not-open when it already is,
     * with weight-not-recorded without a weight, and with surgery-not-finished while one of its Surgeries is
     * unfinished.
     */
    public void complete(Instant now) {
        requireOpen();
        requireWeight("Completing a Visit");
        if (!surgeries.stream().allMatch(Surgery::isFinished)) {
            throw new DomainException(
                    "surgery-not-finished",
                    HttpStatus.CONFLICT,
                    "The Visit " + id + " cannot be completed before each of its Surgeries is finished");
        }
        state = VisitState.COMPLETED;
        completedAt = now;
    }

    /**
     * Records that this Service was performed for the Pet, at the price it costs now. Only one {@code addedByHand} can
     * be removed by itself; any other came with another record, such as a Vaccination. Fails with visit-not-open once
     * the Visit is completed, and with anesthesia-consent-missing when the Service requires anesthesia, unless the
     * Visit has an Anesthesia Consent in force or goes on without one.
     */
    public ServicePerformed performService(
            PricedService service, boolean addedByHand, UUID staffMemberId, Instant now) {
        requireOpen();
        if (service.requiresAnesthesia()) {
            requireAnesthesiaConsent("The Service " + service.serviceId());
        }
        return new ServicePerformed(id, service, addedByHand, staffMemberId, now);
    }

    /**
     * Starts a Surgery with this Veterinarian as its surgeon, whoever is assigned to the Visit. Fails with
     * visit-not-open once the Visit is completed, and with anesthesia-consent-missing, unless the Visit has an
     * Anesthesia Consent in force or goes on without one.
     */
    public Surgery startSurgery(UUID surgeonId, Instant now) {
        requireOpen();
        requireAnesthesiaConsent("A Surgery");
        return new Surgery(id, surgeonId, now);
    }

    /**
     * Finishes a Surgery of this Visit with these texts, written by this Veterinarian. Fails with visit-not-open once
     * the Visit is completed, and as {@link Surgery#finish} does.
     */
    public void finishSurgery(
            Surgery surgery, SurgeryTexts texts, UUID veterinarianId, boolean surgeonWorksAtClinic, Instant now) {
        requireOpen();
        requireAtThisVisit(surgery);
        surgery.finish(texts, veterinarianId, surgeonWorksAtClinic, now);
    }

    /**
     * Replaces the texts of a finished Surgery of this Visit, if {@code expectedVersion} is still the version of the
     * Surgery. Fails with visit-not-open once the Visit is completed, and as {@link Surgery#edit} does.
     */
    public void editSurgery(
            Surgery surgery,
            SurgeryTexts texts,
            UUID veterinarianId,
            boolean surgeonWorksAtClinic,
            long expectedVersion) {
        requireOpen();
        requireAtThisVisit(surgery);
        surgery.edit(texts, veterinarianId, surgeonWorksAtClinic, expectedVersion);
    }

    /**
     * Adds a Medicine to the Prescription of this Visit, dispensed at the unit price it costs now. Fails with
     * visit-not-open once the Visit is completed.
     */
    public PrescribedMedicine prescribe(
            PricedMedicine medicine, String dosage, int quantity, UUID veterinarianId, Instant now) {
        requireOpen();
        return new PrescribedMedicine(id, medicine, dosage, quantity, veterinarianId, now);
    }

    /**
     * Records that this Vaccine was given to the Pet, which is of this species. The Next Due Date defaults to the
     * Vaccination date plus the interval of the Vaccine. Fails with visit-not-open once the Visit is completed, with
     * vaccine-for-other-species, and with next-due-date-not-after-vaccination.
     */
    public Vaccination vaccinate(
            ActiveVaccine vaccine,
            Species petSpecies,
            @Nullable LocalDate nextDueDate,
            UUID veterinarianId,
            Instant now) {
        requireOpen();
        if (vaccine.species() != petSpecies) {
            throw new DomainException(
                    "vaccine-for-other-species",
                    HttpStatus.CONFLICT,
                    "The Vaccine " + vaccine.vaccineId() + " is for a " + vaccine.species() + ", not for a "
                            + petSpecies);
        }
        var vaccinatedOn = LocalDate.ofInstant(now, ClinicTime.ZONE);
        var due = nextDueDate == null ? vaccinatedOn.plusDays(vaccine.nextDoseIntervalDays()) : nextDueDate;
        if (!due.isAfter(vaccinatedOn)) {
            throw new DomainException(
                    "next-due-date-not-after-vaccination",
                    HttpStatus.BAD_REQUEST,
                    "The Next Due Date must be after the Vaccination on " + vaccinatedOn);
        }
        return new Vaccination(id, petId, vaccine, veterinarianId, now, due);
    }

    /**
     * Issues the Health Certificate with this serial number for the Pet, signed by this Veterinarian, with the weight
     * of this Visit and what these records say now. The Visit charges this Service performed for it. Fails with
     * visit-not-open once the Visit is completed, with weight-not-recorded without a weight, and with
     * expiry-date-not-after-date-of-issue.
     */
    public HealthCertificate issueHealthCertificate(
            long serialNumber,
            ServicePerformed billedAs,
            CertifiedRecords records,
            HealthCertificateEntries entries,
            UUID veterinarianId,
            Instant now) {
        requireOpen();
        requireAtThisVisit(billedAs);
        var weight = requireWeight("A Health Certificate");
        var issuedOn = LocalDate.ofInstant(now, ClinicTime.ZONE);
        if (!entries.expiryDate().isAfter(issuedOn)) {
            throw new DomainException(
                    "expiry-date-not-after-date-of-issue",
                    HttpStatus.BAD_REQUEST,
                    "A Health Certificate issued on " + issuedOn + " expires on a later date");
        }
        return new HealthCertificate(serialNumber, this, weight, billedAs, records, entries, veterinarianId, now);
    }

    /**
     * Revokes a Health Certificate issued at this Visit, for this reason. While the Visit is open, it no longer charges
     * this Service performed for it; once it is completed, its Invoice stays as it is. Fails as
     * {@link HealthCertificate#revoke} does.
     */
    public void revokeHealthCertificate(
            HealthCertificate healthCertificate,
            ServicePerformed billedAs,
            String reason,
            UUID veterinarianId,
            Instant now) {
        requireAtThisVisit(billedAs);
        if (!healthCertificate.servicePerformedId().equals(billedAs.id())) {
            throw new IllegalArgumentException("The Service performed " + billedAs.id()
                    + " is not the one of Health Certificate " + healthCertificate.id());
        }
        healthCertificate.revoke(reason, veterinarianId, now);
        if (state == VisitState.OPEN) {
            billedAs.takeOff(veterinarianId, now);
        }
    }

    /**
     * Records the Anesthesia Consent signed on paper for this Visit at this local time, with the key of the photo of
     * the paper. Fails with visit-not-open once the Visit is completed, and with signing-time-in-future.
     */
    public AnesthesiaConsent recordAnesthesiaConsent(
            String signerName, LocalDateTime signedAt, String photoKey, UUID staffMemberId, Instant now) {
        requireOpen();
        if (signedAt.isAfter(LocalDateTime.ofInstant(now, ClinicTime.ZONE))) {
            throw new DomainException(
                    "signing-time-in-future",
                    HttpStatus.BAD_REQUEST,
                    "An Anesthesia Consent is recorded after it was signed, not before");
        }
        return new AnesthesiaConsent(id, signerName, signedAt, photoKey, staffMemberId, now);
    }

    /**
     * Records the decision of this Veterinarian that the Visit goes on without an Anesthesia Consent, for this reason.
     * Fails with visit-not-open once the Visit is completed, with already-going-on-without-anesthesia-consent when it
     * was decided before, and with anesthesia-consent-in-force when the Visit has one.
     */
    public void goOnWithoutAnesthesiaConsent(String reason, UUID decidedBy, Instant now) {
        requireOpen();
        if (withoutAnesthesiaConsent != null) {
            throw new DomainException(
                    "already-going-on-without-anesthesia-consent",
                    HttpStatus.CONFLICT,
                    "It was decided already that the Visit " + id + " goes on without an Anesthesia Consent");
        }
        if (hasAnesthesiaConsentInForce()) {
            throw new DomainException(
                    "anesthesia-consent-in-force",
                    HttpStatus.CONFLICT,
                    "The Visit " + id + " has an Anesthesia Consent, so it does not go on without one");
        }
        withoutAnesthesiaConsent = new WithoutAnesthesiaConsent(decidedBy, reason, now);
    }

    /**
     * Prices a Service performed at this Visit again at the list price of the Weight Tier for the weight now recorded.
     * Fails with visit-not-open once the Visit is completed.
     */
    public void repriceForWeight(ServicePerformed performed, long listPrice) {
        requireOpen();
        requireAtThisVisit(performed);
        performed.repriceForWeight(listPrice);
    }

    /**
     * Charges another price for a Service performed at this Visit, for this reason, if {@code expectedVersion} is still
     * the version of the Service performed. Fails with visit-not-open once the Visit is completed.
     */
    public void overridePrice(
            ServicePerformed performed, long price, String reason, UUID veterinarianId, long expectedVersion) {
        requireOpen();
        requireAtThisVisit(performed);
        performed.overridePrice(price, reason, veterinarianId, expectedVersion);
    }

    /**
     * Removes a Service performed at this Visit, which was added by mistake or not done after all. Fails with
     * visit-not-open once the Visit is completed, and as {@link ServicePerformed#remove} does when it came with another
     * record.
     */
    public void removeService(ServicePerformed performed, UUID staffMemberId, Instant now) {
        requireOpen();
        requireAtThisVisit(performed);
        performed.remove(staffMemberId, now);
    }

    /** The weight of the Pet at this Visit; fails with weight-not-recorded while there is none. */
    private BigDecimal requireWeight(String whatNeedsIt) {
        if (weightKg == null) {
            throw new DomainException(
                    "weight-not-recorded",
                    HttpStatus.CONFLICT,
                    whatNeedsIt + " needs the weight of the Pet, which is not recorded at the Visit " + id);
        }
        return weightKg;
    }

    /** Fails with anesthesia-consent-missing, unless one is in force or a Veterinarian decided to go on without one. */
    private void requireAnesthesiaConsent(String whatNeedsIt) {
        if (withoutAnesthesiaConsent == null && !hasAnesthesiaConsentInForce()) {
            throw new DomainException(
                    "anesthesia-consent-missing",
                    HttpStatus.CONFLICT,
                    whatNeedsIt + " requires anesthesia, and the Visit " + id + " has no Anesthesia Consent");
        }
    }

    private boolean hasAnesthesiaConsentInForce() {
        return anesthesiaConsents.stream().anyMatch(AnesthesiaConsent::isInForce);
    }

    private void requireAtThisVisit(ServicePerformed performed) {
        if (!performed.visitId().equals(id)) {
            throw new IllegalArgumentException("The Service performed " + performed.id() + " is not at Visit " + id);
        }
    }

    private void requireAtThisVisit(Surgery surgery) {
        if (!surgery.visitId().equals(id)) {
            throw new IllegalArgumentException("The Surgery " + surgery.id() + " is not at Visit " + id);
        }
    }

    private void requireVersion(long expectedVersion) {
        if (version == null || version != expectedVersion) {
            throw new ConcurrentModificationException();
        }
    }

    /** Fails with visit-not-open once the Visit is completed. */
    public void requireOpen() {
        if (state != VisitState.OPEN) {
            throw new DomainException(
                    "visit-not-open", HttpStatus.CONFLICT, "The Visit " + id + " is already completed");
        }
    }

    public UUID id() {
        return id;
    }

    /** The Appointment whose check-in started it; empty for a walk-in or an Emergency Visit. */
    public Optional<UUID> appointmentId() {
        return Optional.ofNullable(appointmentId);
    }

    public UUID customerId() {
        return customerId;
    }

    public UUID petId() {
        return petId;
    }

    public UUID clinicId() {
        return clinicId;
    }

    public UUID veterinarianId() {
        return veterinarianId;
    }

    public boolean emergency() {
        return emergency;
    }

    public VisitState state() {
        return state;
    }

    /** What the Pet weighs at this Visit; empty until it is recorded. */
    public Optional<BigDecimal> weightKg() {
        return Optional.ofNullable(weightKg);
    }

    public Instant startedAt() {
        return startedAt;
    }

    public Optional<Instant> completedAt() {
        return Optional.ofNullable(completedAt);
    }

    public MedicalRecord medicalRecord() {
        return new MedicalRecord(symptoms, diagnosis, treatmentPlan, internalNote);
    }

    /** The decision that the Visit goes on without an Anesthesia Consent; empty unless a Veterinarian made it. */
    public Optional<WithoutAnesthesiaConsent> withoutAnesthesiaConsent() {
        return Optional.ofNullable(withoutAnesthesiaConsent);
    }

    /** The Addenda of the locked Medical Record, in the order they were added. */
    public List<Addendum> addenda() {
        return List.copyOf(addenda);
    }

    /** The optimistic-lock version, which grows with every change. */
    public long savedVersion() {
        return Objects.requireNonNull(version, "A Visit has a version once it is saved");
    }
}
