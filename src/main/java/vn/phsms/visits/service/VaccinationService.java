package vn.phsms.visits.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.catalog.CatalogFacade;
import vn.phsms.clinics.ClinicsFacade;
import vn.phsms.customers.CustomersFacade;
import vn.phsms.shared.Actor;
import vn.phsms.visits.repository.VaccinationRepository;

/** The Vaccinations given at the Visits of a Clinic, as its Veterinarians record them. */
@Service
public class VaccinationService {

    private static final Logger log = LoggerFactory.getLogger(VaccinationService.class);

    private final VisitService visits;
    private final ServicePerformedService servicesPerformed;
    private final VaccinationRepository vaccinations;
    private final CatalogFacade catalog;
    private final CustomersFacade customers;
    private final ClinicsFacade clinics;
    private final Clock clock;

    VaccinationService(
            VisitService visits,
            ServicePerformedService servicesPerformed,
            VaccinationRepository vaccinations,
            CatalogFacade catalog,
            CustomersFacade customers,
            ClinicsFacade clinics,
            Clock clock) {
        this.visits = visits;
        this.servicesPerformed = servicesPerformed;
        this.vaccinations = vaccinations;
        this.catalog = catalog;
        this.customers = customers;
        this.clinics = clinics;
        this.clock = clock;
    }

    /**
     * Records a Vaccination at an open Visit of this Veterinarian's Clinic, and adds the Service of the Vaccine to the
     * Visit as {@link ServicePerformedService#addForRecord} does, failing as it does. Without a {@code nextDueDate} the
     * Vaccine suggests it. Fails with vaccine-not-found, vaccine-deactivated, vaccine-for-other-species when the
     * Vaccine is not for the species of the Pet, and with next-due-date-not-after-vaccination.
     */
    @Transactional
    public VaccinationAtClinic vaccinate(
            Actor veterinarian, UUID visitId, UUID vaccineId, @Nullable LocalDate nextDueDate) {
        var visit = visits.lockAtClinicOf(veterinarian, visitId);
        var vaccine = catalog.activeVaccine(vaccineId);
        var petSpecies = customers.petSpecies(visit.petId());
        var vaccination = vaccinations.saveAndFlush(
                visit.vaccinate(vaccine, petSpecies, nextDueDate, veterinarian.id(), clock.instant()));
        servicesPerformed.addForRecord(veterinarian, visitId, vaccine.serviceId());
        log.info("Veterinarian {} gave Vaccine {} at Visit {}", veterinarian.id(), vaccineId, visitId);
        var clinicName = clinics.clinicNames(List.of(visit.clinicId())).get(visit.clinicId());
        return new VaccinationAtClinic(vaccination, visit.clinicId(), clinicName, false);
    }
}
