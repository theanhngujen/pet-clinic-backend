package vn.phsms.visits.service;

import static java.util.stream.Collectors.toMap;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.clinics.ClinicsFacade;
import vn.phsms.customers.CustomersFacade;
import vn.phsms.visits.DueVaccination;
import vn.phsms.visits.entity.Vaccination;
import vn.phsms.visits.entity.Visit;
import vn.phsms.visits.repository.VaccinationRepository;
import vn.phsms.visits.repository.VisitRepository;

/**
 * The Vaccination Record of a Pet at every Clinic, as its Customer and staff read it, and the Vaccinations of all Pets
 * that are due.
 */
@Service
public class VaccinationRecordService {

    private final VaccinationRepository vaccinations;
    private final VisitRepository visits;
    private final CustomersFacade customers;
    private final ClinicsFacade clinics;

    VaccinationRecordService(
            VaccinationRepository vaccinations,
            VisitRepository visits,
            CustomersFacade customers,
            ClinicsFacade clinics) {
        this.vaccinations = vaccinations;
        this.visits = visits;
        this.customers = customers;
        this.clinics = clinics;
    }

    /**
     * The Vaccination Record of a Pet of this Customer Account's Customer, from every Clinic, latest first. Fails with
     * pet-not-found when there is no such Pet or it is another Customer's.
     */
    @Transactional(readOnly = true)
    public List<VaccinationAtClinic> ofOwnPet(UUID customerAccountId, UUID petId) {
        customers.requireOwnPet(customerAccountId, petId);
        return recordOf(petId);
    }

    /**
     * The Vaccination Record of a Pet from every Clinic, latest first: staff of every Clinic and Admins read a Pet's
     * history. Fails with pet-not-found when there is no such Pet.
     */
    @Transactional(readOnly = true)
    public List<VaccinationAtClinic> ofPet(UUID petId) {
        customers.requirePet(petId);
        return recordOf(petId);
    }

    /** The Vaccinations of every Clinic whose Next Due Date is within these dates and is not superseded. */
    @Transactional(readOnly = true)
    public List<DueVaccination> dueWithin(LocalDate from, LocalDate to) {
        return vaccinations.findDueWithin(from, to);
    }

    /** A Vaccination is superseded by the same rule as in {@link VaccinationRepository#findDueWithin}. */
    private List<VaccinationAtClinic> recordOf(UUID petId) {
        var latestFirst = vaccinations.findByPetIdOrderByVaccinatedAtDescIdDesc(petId);
        var clinicIds = visits
                .findAllById(latestFirst.stream().map(Vaccination::visitId).toList())
                .stream()
                .collect(toMap(Visit::id, Visit::clinicId));
        var clinicNames = clinics.clinicNames(Set.copyOf(clinicIds.values()));
        var laterVaccines = new HashSet<UUID>();
        var found = new ArrayList<VaccinationAtClinic>();
        for (var vaccination : latestFirst) {
            var clinicId = clinicIds.get(vaccination.visitId());
            var superseded = !laterVaccines.add(vaccination.vaccineId());
            found.add(new VaccinationAtClinic(vaccination, clinicId, clinicNames.get(clinicId), superseded));
        }
        return found;
    }
}
