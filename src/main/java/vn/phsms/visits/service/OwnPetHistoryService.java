package vn.phsms.visits.service;

import static java.util.stream.Collectors.groupingBy;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.clinics.ClinicsFacade;
import vn.phsms.customers.CustomersFacade;
import vn.phsms.visits.entity.PrescribedMedicine;
import vn.phsms.visits.entity.ServicePerformed;
import vn.phsms.visits.entity.Surgery;
import vn.phsms.visits.entity.Visit;
import vn.phsms.visits.entity.VisitState;
import vn.phsms.visits.repository.PrescribedMedicineRepository;
import vn.phsms.visits.repository.ServicePerformedRepository;
import vn.phsms.visits.repository.SurgeryRepository;
import vn.phsms.visits.repository.VisitRepository;

/** The history of a Pet at every Clinic, as its Customer reads it in the app. */
@Service
public class OwnPetHistoryService {

    private final VisitRepository visits;
    private final ServicePerformedRepository servicesPerformed;
    private final PrescribedMedicineRepository prescribedMedicines;
    private final SurgeryRepository surgeries;
    private final CustomersFacade customers;
    private final ClinicsFacade clinics;

    OwnPetHistoryService(
            VisitRepository visits,
            ServicePerformedRepository servicesPerformed,
            PrescribedMedicineRepository prescribedMedicines,
            SurgeryRepository surgeries,
            CustomersFacade customers,
            ClinicsFacade clinics) {
        this.visits = visits;
        this.servicesPerformed = servicesPerformed;
        this.prescribedMedicines = prescribedMedicines;
        this.surgeries = surgeries;
        this.customers = customers;
        this.clinics = clinics;
    }

    /**
     * The completed Visits of a Pet of this Customer Account's Customer, latest first, each with the Services performed
     * and its Surgeries. Fails with pet-not-found when there is no such Pet or it is another Customer's.
     */
    @Transactional(readOnly = true)
    public List<PastVisit> pastVisits(UUID customerAccountId, UUID petId) {
        customers.requireOwnPet(customerAccountId, petId);
        var completed = visits.findByPetIdAndStateOrderByStartedAtDescIdDesc(petId, VisitState.COMPLETED);
        var servicesByVisit =
                servicesPerformed.findByVisitIdInAndRemovedAtIsNullOrderByAddedAtAscIdAsc(visitIds(completed)).stream()
                        .collect(groupingBy(ServicePerformed::visitId));
        var surgeriesByVisit = surgeries.findByVisitIdInOrderByStartedAtAscIdAsc(visitIds(completed)).stream()
                .collect(groupingBy(Surgery::visitId));
        var clinicNames = clinics.clinicNames(clinicIds(completed));
        return completed.stream()
                .map(visit -> new PastVisit(
                        visit,
                        clinicNames.get(visit.clinicId()),
                        servicesByVisit.getOrDefault(visit.id(), List.of()),
                        surgeriesByVisit.getOrDefault(visit.id(), List.of())))
                .toList();
    }

    /**
     * The Prescriptions of a Pet of this Customer Account's Customer, open Visits included, latest Visit first. A Visit
     * without a Prescription is left out. Fails with pet-not-found when there is no such Pet or it is another
     * Customer's.
     */
    @Transactional(readOnly = true)
    public List<Prescription> prescriptions(UUID customerAccountId, UUID petId) {
        customers.requireOwnPet(customerAccountId, petId);
        var all = visits.findByPetIdOrderByStartedAtDescIdDesc(petId);
        var medicinesByVisit = prescribedMedicines.findByVisitIdInOrderByPrescribedAtAscIdAsc(visitIds(all)).stream()
                .collect(groupingBy(PrescribedMedicine::visitId));
        var prescribed = all.stream()
                .filter(visit -> medicinesByVisit.containsKey(visit.id()))
                .toList();
        var clinicNames = clinics.clinicNames(clinicIds(prescribed));
        return prescribed.stream()
                .map(visit ->
                        new Prescription(visit, clinicNames.get(visit.clinicId()), medicinesByVisit.get(visit.id())))
                .toList();
    }

    private static List<UUID> visitIds(List<Visit> found) {
        return found.stream().map(Visit::id).toList();
    }

    private static List<UUID> clinicIds(List<Visit> found) {
        return found.stream().map(Visit::clinicId).distinct().toList();
    }

    /**
     * A completed Visit with the current name of its Clinic, the Services performed, in the order added, and its
     * Surgeries, in the order started. Customers see only the aftercare of a Surgery.
     */
    public record PastVisit(
            Visit visit, String clinicName, List<ServicePerformed> servicesPerformed, List<Surgery> surgeries) {}

    /** The Prescription of a Visit with the current name of its Clinic, in the order it was written. */
    public record Prescription(Visit visit, String clinicName, List<PrescribedMedicine> medicines) {}
}
