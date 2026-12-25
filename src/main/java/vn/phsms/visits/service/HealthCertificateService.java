package vn.phsms.visits.service;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.catalog.CatalogFacade;
import vn.phsms.clinics.ClinicsFacade;
import vn.phsms.customers.CustomersFacade;
import vn.phsms.shared.Actor;
import vn.phsms.shared.DomainException;
import vn.phsms.staff.StaffFacade;
import vn.phsms.visits.entity.CertifiedRecords;
import vn.phsms.visits.entity.HealthCertificate;
import vn.phsms.visits.entity.HealthCertificateEntries;
import vn.phsms.visits.entity.Visit;
import vn.phsms.visits.repository.HealthCertificateRepository;
import vn.phsms.visits.repository.ServicePerformedRepository;
import vn.phsms.visits.repository.VaccinationRepository;

/**
 * Health Certificates, as the Veterinarians of a Clinic issue them at its Visits and revoke them, and as the Customer
 * of the Pet, staff of every Clinic and Admins read them. What they hold is never logged.
 */
@Service
public class HealthCertificateService {

    private static final Logger log = LoggerFactory.getLogger(HealthCertificateService.class);

    private final VisitService visits;
    private final ServicePerformedService servicesPerformed;
    private final ServicePerformedRepository billedServices;
    private final HealthCertificateRepository healthCertificates;
    private final VaccinationRepository vaccinations;
    private final CatalogFacade catalog;
    private final CustomersFacade customers;
    private final ClinicsFacade clinics;
    private final StaffFacade staff;
    private final Clock clock;

    HealthCertificateService(
            VisitService visits,
            ServicePerformedService servicesPerformed,
            ServicePerformedRepository billedServices,
            HealthCertificateRepository healthCertificates,
            VaccinationRepository vaccinations,
            CatalogFacade catalog,
            CustomersFacade customers,
            ClinicsFacade clinics,
            StaffFacade staff,
            Clock clock) {
        this.visits = visits;
        this.servicesPerformed = servicesPerformed;
        this.billedServices = billedServices;
        this.healthCertificates = healthCertificates;
        this.vaccinations = vaccinations;
        this.catalog = catalog;
        this.customers = customers;
        this.clinics = clinics;
        this.staff = staff;
        this.clock = clock;
    }

    /**
     * Issues a Health Certificate now at an open Visit of this Veterinarian's Clinic, whoever is assigned to it, with
     * what the system knows about the Pet at this moment, and adds the Service an Admin chose for Health Certificates
     * to the Visit. Fails, in this order, as {@link VisitService#lockAtClinicOf}, {@link Visit#requireOpen},
     * {@link CustomersFacade#petToCertify}, {@link CatalogFacade#serviceOfHealthCertificates},
     * {@link ServicePerformedService#addForRecord} and {@link Visit#issueHealthCertificate} do.
     */
    @Transactional
    public NamedHealthCertificate issue(Actor veterinarian, UUID visitId, HealthCertificateEntries entries) {
        // Locked, so the Visit is neither completed nor weighed again before its Health Certificate is saved.
        var visit = visits.lockAtClinicOf(veterinarian, visitId);
        visit.requireOpen();
        var records = recordsToCertify(visit, veterinarian.id());
        var performed = servicesPerformed.addForRecord(veterinarian, visitId, catalog.serviceOfHealthCertificates());
        var issued = healthCertificates.saveAndFlush(visit.issueHealthCertificate(
                healthCertificates.nextSerialNumber(),
                performed,
                records,
                entries,
                veterinarian.id(),
                clock.instant()));
        log.info("Veterinarian {} issued Health Certificate {} at Visit {}", veterinarian.id(), issued.id(), visitId);
        return new NamedHealthCertificate(issued, null);
    }

    /**
     * Revokes a Health Certificate issued at a Visit of this Veterinarian's Clinic, for this reason, whoever issued it.
     * Fails as {@link VisitService#lockAtClinicOf} does, with health-certificate-not-found when none with this id was
     * issued at the Visit, and as {@link Visit#revokeHealthCertificate} does.
     */
    @Transactional
    public NamedHealthCertificate revoke(Actor veterinarian, UUID visitId, UUID healthCertificateId, String reason) {
        // Locked, so the Visit is not completed meanwhile, and a second revocation finds the first.
        var visit = visits.lockAtClinicOf(veterinarian, visitId);
        var healthCertificate = healthCertificates
                .findByIdAndVisitId(healthCertificateId, visitId)
                .orElseThrow(() -> new DomainException(
                        "health-certificate-not-found",
                        HttpStatus.NOT_FOUND,
                        "No Health Certificate with the id " + healthCertificateId + " was issued at Visit "
                                + visitId));
        var billedAs =
                billedServices.findById(healthCertificate.servicePerformedId()).orElseThrow();
        visit.revokeHealthCertificate(healthCertificate, billedAs, reason, veterinarian.id(), clock.instant());
        billedServices.save(billedAs);
        var revoked = healthCertificates.saveAndFlush(healthCertificate);
        // The reason is never logged: it may be clinical content.
        log.info(
                "Veterinarian {} revoked Health Certificate {} of Visit {}",
                veterinarian.id(),
                healthCertificateId,
                visitId);
        return withNames(List.of(revoked)).getFirst();
    }

    /**
     * The Health Certificates of a Pet of this Customer Account's Customer, from every Clinic and also from open
     * Visits, latest first. Fails as {@link CustomersFacade#requireOwnPet} does.
     */
    @Transactional(readOnly = true)
    public List<HealthCertificate> ofOwnPet(UUID customerAccountId, UUID petId) {
        customers.requireOwnPet(customerAccountId, petId);
        return healthCertificates.findByPetIdOrderByIssuedAtDescIdDesc(petId);
    }

    /**
     * The Health Certificates of a Pet from every Clinic, latest first: staff of every Clinic and Admins read a Pet's
     * history. Fails as {@link CustomersFacade#requirePet} does.
     */
    @Transactional(readOnly = true)
    public List<NamedHealthCertificate> ofPet(UUID petId) {
        customers.requirePet(petId);
        return withNames(healthCertificates.findByPetIdOrderByIssuedAtDescIdDesc(petId));
    }

    private List<NamedHealthCertificate> withNames(List<HealthCertificate> found) {
        var usernames = staff.usernames(found.stream()
                .flatMap(healthCertificate -> healthCertificate.revokedBy().stream())
                .collect(Collectors.toSet()));
        return found.stream()
                .map(healthCertificate -> new NamedHealthCertificate(
                        healthCertificate,
                        healthCertificate.revokedBy().map(usernames::get).orElse(null)))
                .toList();
    }

    private CertifiedRecords recordsToCertify(Visit visit, UUID veterinarianId) {
        return new CertifiedRecords(
                customers.petToCertify(visit.petId()),
                vaccinations.findByPetIdOrderByVaccinatedAtDescIdDesc(visit.petId()),
                clinics.clinicDetails(visit.clinicId()),
                Objects.requireNonNull(
                        staff.usernames(List.of(veterinarianId)).get(veterinarianId),
                        "Staff members are never deleted"));
    }
}
