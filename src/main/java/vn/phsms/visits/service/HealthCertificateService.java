package vn.phsms.visits.service;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.catalog.CatalogFacade;
import vn.phsms.clinics.ClinicsFacade;
import vn.phsms.customers.CustomersFacade;
import vn.phsms.shared.Actor;
import vn.phsms.staff.StaffFacade;
import vn.phsms.visits.entity.CertifiedRecords;
import vn.phsms.visits.entity.HealthCertificate;
import vn.phsms.visits.entity.HealthCertificateEntries;
import vn.phsms.visits.entity.Visit;
import vn.phsms.visits.repository.HealthCertificateRepository;
import vn.phsms.visits.repository.VaccinationRepository;

/**
 * Health Certificates, as the Veterinarians of a Clinic issue them at its Visits, and as the Customer of the Pet, staff
 * of every Clinic and Admins read them. What they hold is never logged.
 */
@Service
public class HealthCertificateService {

    private static final Logger log = LoggerFactory.getLogger(HealthCertificateService.class);

    private final VisitService visits;
    private final ServicePerformedService servicesPerformed;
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
            HealthCertificateRepository healthCertificates,
            VaccinationRepository vaccinations,
            CatalogFacade catalog,
            CustomersFacade customers,
            ClinicsFacade clinics,
            StaffFacade staff,
            Clock clock) {
        this.visits = visits;
        this.servicesPerformed = servicesPerformed;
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
    public HealthCertificate issue(Actor veterinarian, UUID visitId, HealthCertificateEntries entries) {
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
        return issued;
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
    public List<HealthCertificate> ofPet(UUID petId) {
        customers.requirePet(petId);
        return healthCertificates.findByPetIdOrderByIssuedAtDescIdDesc(petId);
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
