package vn.phsms.visits.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.DynamicUpdate;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import vn.phsms.shared.ClinicTime;
import vn.phsms.shared.DomainException;
import vn.phsms.shared.Sex;
import vn.phsms.shared.Species;

/**
 * What a Veterinarian certified about a Pet at a Visit, for its export: their findings, an expiry date, and what the
 * system knew about the Pet, its Customer, its Vaccinations and the Clinic at that moment. That never changes: a later
 * change of any of them leaves it as it was signed. A wrong one is revoked, with a reason, and stays readable. The
 * findings, the Microchip number, the phone number and that reason are never logged.
 */
@Entity
// The database lets the application update the columns of the revocation only.
@DynamicUpdate
@Table(schema = "visits", name = "health_certificate")
public class HealthCertificate {

    @Id
    private UUID id;

    private String number;

    private UUID visitId;

    private UUID servicePerformedId;

    private UUID petId;

    private UUID clinicId;

    private String petName;

    @Enumerated(EnumType.STRING)
    private Species species;

    private @Nullable String breed;

    @Enumerated(EnumType.STRING)
    private @Nullable Sex sex;

    private @Nullable LocalDate dateOfBirth;

    private @Nullable String microchipNumber;

    private BigDecimal weightKg;

    private String customerName;

    private String customerPhoneNumber;

    private @Nullable String customerAddress;

    @ElementCollection
    @CollectionTable(
            schema = "visits",
            name = "certified_vaccination",
            joinColumns = @JoinColumn(name = "health_certificate_id"))
    @OrderColumn(name = "position")
    private List<CertifiedVaccination> vaccinations = new ArrayList<>();

    private String findings;

    private @Nullable String destinationCountry;

    private Instant issuedAt;

    private LocalDate expiryDate;

    private UUID issuedBy;

    private String veterinarianUsername;

    private String clinicName;

    private String clinicAddress;

    private String clinicPhone;

    private @Nullable UUID revokedBy;

    private @Nullable Instant revokedAt;

    private @Nullable String revocationReason;

    protected HealthCertificate() {
        // For JPA.
    }

    /** Only {@link Visit} issues one, while it is open. */
    HealthCertificate(
            long serialNumber,
            Visit visit,
            BigDecimal weightKg,
            ServicePerformed billedAs,
            CertifiedRecords records,
            HealthCertificateEntries entries,
            UUID issuedBy,
            Instant issuedAt) {
        this.id = UUID.randomUUID();
        this.visitId = visit.id();
        this.servicePerformedId = billedAs.id();
        this.petId = visit.petId();
        this.clinicId = visit.clinicId();
        this.weightKg = weightKg;
        this.issuedBy = issuedBy;
        this.issuedAt = issuedAt;
        this.number = String.format(Locale.ROOT, "HC-%d-%06d", issuedOn().getYear(), serialNumber);
        copy(records);
        this.findings = entries.findings();
        this.destinationCountry = entries.destinationCountry();
        this.expiryDate = entries.expiryDate();
    }

    private void copy(CertifiedRecords records) {
        var pet = records.pet();
        this.petName = pet.name();
        this.species = pet.species();
        this.breed = pet.breed();
        this.sex = pet.sex();
        this.dateOfBirth = pet.dateOfBirth();
        this.microchipNumber = pet.microchipNumber();
        this.customerName = pet.customerName();
        this.customerPhoneNumber = pet.customerPhoneNumber();
        this.customerAddress = pet.customerAddress();
        records.vaccinationRecord().stream().map(CertifiedVaccination::new).forEach(vaccinations::add);
        this.clinicName = records.clinic().name();
        this.clinicAddress = records.clinic().address();
        this.clinicPhone = records.clinic().phone();
        this.veterinarianUsername = records.veterinarianUsername();
    }

    /**
     * Revokes it now for this reason. Fails with health-certificate-already-revoked when it was revoked before. Only
     * {@link Visit} revokes one, also after it is completed.
     */
    void revoke(String reason, UUID veterinarianId, Instant now) {
        if (revokedAt != null) {
            throw new DomainException(
                    "health-certificate-already-revoked",
                    HttpStatus.CONFLICT,
                    "The Health Certificate " + id + " is already revoked");
        }
        this.revokedBy = veterinarianId;
        this.revokedAt = now;
        this.revocationReason = reason.strip();
    }

    public UUID id() {
        return id;
    }

    /** What people read and write down, such as {@code HC-2026-000123}. No other Health Certificate has it. */
    public String number() {
        return number;
    }

    public UUID visitId() {
        return visitId;
    }

    /**
     * The Service performed the Visit charges for this Health Certificate, and for no other. It is off the Visit when
     * this was revoked while the Visit was open.
     */
    public UUID servicePerformedId() {
        return servicePerformedId;
    }

    public UUID petId() {
        return petId;
    }

    /** The Clinic of the Visit. */
    public UUID clinicId() {
        return clinicId;
    }

    public String petName() {
        return petName;
    }

    public Species species() {
        return species;
    }

    public Optional<String> breed() {
        return Optional.ofNullable(breed);
    }

    public Optional<Sex> sex() {
        return Optional.ofNullable(sex);
    }

    public Optional<LocalDate> dateOfBirth() {
        return Optional.ofNullable(dateOfBirth);
    }

    /** Never logged; empty when the Pet had no Microchip on record. */
    public Optional<String> microchipNumber() {
        return Optional.ofNullable(microchipNumber);
    }

    /** What the Pet weighed at the Visit. */
    public BigDecimal weightKg() {
        return weightKg;
    }

    public String customerName() {
        return customerName;
    }

    /** In E.164 form; never logged. */
    public String customerPhoneNumber() {
        return customerPhoneNumber;
    }

    /** Empty when the Customer had not given one. */
    public Optional<String> customerAddress() {
        return Optional.ofNullable(customerAddress);
    }

    /** The Vaccinations the Pet had at every Clinic, latest first. */
    public List<CertifiedVaccination> vaccinations() {
        return List.copyOf(vaccinations);
    }

    /** Never logged. */
    public String findings() {
        return findings;
    }

    public Optional<String> destinationCountry() {
        return Optional.ofNullable(destinationCountry);
    }

    /** The date of issue, a local date in Asia/Ho_Chi_Minh. */
    public LocalDate issuedOn() {
        return LocalDate.ofInstant(issuedAt, ClinicTime.ZONE);
    }

    /** Local date in Asia/Ho_Chi_Minh, after the date of issue. */
    public LocalDate expiryDate() {
        return expiryDate;
    }

    /** The Veterinarian who issued it. */
    public UUID issuedBy() {
        return issuedBy;
    }

    public String veterinarianUsername() {
        return veterinarianUsername;
    }

    public String clinicName() {
        return clinicName;
    }

    public String clinicAddress() {
        return clinicAddress;
    }

    public String clinicPhone() {
        return clinicPhone;
    }

    /** The Veterinarian who revoked it; empty unless one did. */
    public Optional<UUID> revokedBy() {
        return Optional.ofNullable(revokedBy);
    }

    /** The date it was revoked, a local date in Asia/Ho_Chi_Minh; empty unless it was. */
    public Optional<LocalDate> revokedOn() {
        return Optional.ofNullable(revokedAt).map(revoked -> LocalDate.ofInstant(revoked, ClinicTime.ZONE));
    }

    /** Why it was revoked, for staff and Admins only; never logged. Empty unless it was. */
    public Optional<String> revocationReason() {
        return Optional.ofNullable(revocationReason);
    }
}
