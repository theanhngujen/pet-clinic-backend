package vn.phsms.visits.service;

import static java.util.stream.Collectors.toMap;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
import vn.phsms.visits.entity.Vaccination;
import vn.phsms.visits.entity.Visit;
import vn.phsms.visits.repository.VaccinationRepository;
import vn.phsms.visits.repository.VisitRepository;

/** The Vaccinations of a Pet: recorded at a Visit by its Clinic, and read together as its Vaccination Record. */
@Service
public class VaccinationService {

    private static final Logger log = LoggerFactory.getLogger(VaccinationService.class);

    private final VisitService visits;
    private final VisitRepository visitRepository;
    private final ServicePerformedService servicesPerformed;
    private final VaccinationRepository vaccinations;
    private final CatalogFacade catalog;
    private final CustomersFacade customers;
    private final ClinicsFacade clinics;
    private final Clock clock;

    VaccinationService(
            VisitService visits,
            VisitRepository visitRepository,
            ServicePerformedService servicesPerformed,
            VaccinationRepository vaccinations,
            CatalogFacade catalog,
            CustomersFacade customers,
            ClinicsFacade clinics,
            Clock clock) {
        this.visits = visits;
        this.visitRepository = visitRepository;
        this.servicesPerformed = servicesPerformed;
        this.vaccinations = vaccinations;
        this.catalog = catalog;
        this.customers = customers;
        this.clinics = clinics;
        this.clock = clock;
    }

    /**
     * Records a Vaccination at an open Visit of this Veterinarian's Clinic, and adds the Service of the Vaccine to the
     * Visit as {@link ServicePerformedService#add} does, failing as it does. Without a {@code nextDueDate} the Vaccine
     * suggests it. Fails with vaccine-not-found, vaccine-deactivated, vaccine-for-other-species when the Vaccine is not
     * for the species of the Pet, and with next-due-date-not-after-vaccination.
     */
    @Transactional
    public RecordedVaccination vaccinate(
            Actor veterinarian, UUID visitId, UUID vaccineId, @Nullable LocalDate nextDueDate) {
        var visit = visits.lockAtClinicOf(veterinarian, visitId);
        var vaccine = catalog.activeVaccine(vaccineId);
        var petSpecies = customers.petSpecies(visit.petId());
        var vaccination = vaccinations.saveAndFlush(
                visit.vaccinate(vaccine, petSpecies, nextDueDate, veterinarian.id(), clock.instant()));
        servicesPerformed.add(veterinarian, visitId, vaccine.serviceId());
        log.info("Veterinarian {} gave Vaccine {} at Visit {}", veterinarian.id(), vaccineId, visitId);
        var clinicName = clinics.clinicNames(List.of(visit.clinicId())).get(visit.clinicId());
        return new RecordedVaccination(vaccination, visit.clinicId(), clinicName, false);
    }

    /**
     * The Vaccination Record of a Pet of this Customer Account's Customer, from every Clinic, latest first. Fails with
     * pet-not-found when there is no such Pet or it is another Customer's.
     */
    @Transactional(readOnly = true)
    public List<RecordedVaccination> recordOfOwnPet(UUID customerAccountId, UUID petId) {
        customers.requireOwnPet(customerAccountId, petId);
        return recordOf(petId);
    }

    /**
     * The Vaccination Record of a Pet from every Clinic, latest first: staff of every Clinic read a Pet's history.
     * Fails with pet-not-found when there is no such Pet.
     */
    @Transactional(readOnly = true)
    public List<RecordedVaccination> recordOfPet(UUID petId) {
        customers.requirePet(petId);
        return recordOf(petId);
    }

    private List<RecordedVaccination> recordOf(UUID petId) {
        var latestFirst = vaccinations.findByPetIdOrderByVaccinatedAtDescIdDesc(petId);
        var clinicIds = visitRepository
                .findAllById(latestFirst.stream().map(Vaccination::visitId).toList())
                .stream()
                .collect(toMap(Visit::id, Visit::clinicId));
        var clinicNames = clinics.clinicNames(Set.copyOf(clinicIds.values()));
        var laterVaccines = new HashSet<UUID>();
        var found = new ArrayList<RecordedVaccination>();
        for (var vaccination : latestFirst) {
            var clinicId = clinicIds.get(vaccination.visitId());
            var superseded = !laterVaccines.add(vaccination.vaccineId());
            found.add(new RecordedVaccination(vaccination, clinicId, clinicNames.get(clinicId), superseded));
        }
        return found;
    }

    /**
     * A Vaccination with the Clinic that gave it, by its current name, and whether a later Vaccination of the same
     * Vaccine superseded its Next Due Date.
     */
    public record RecordedVaccination(Vaccination vaccination, UUID clinicId, String clinicName, boolean superseded) {}
}
