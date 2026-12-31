package vn.phsms.visits.service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.clinics.ClinicsFacade;
import vn.phsms.customers.CustomersFacade;
import vn.phsms.shared.Actor;
import vn.phsms.shared.ClinicTime;
import vn.phsms.staff.StaffFacade;
import vn.phsms.visits.entity.Addendum;
import vn.phsms.visits.entity.PrescribedMedicine;
import vn.phsms.visits.entity.Surgery;
import vn.phsms.visits.entity.Visit;
import vn.phsms.visits.entity.VisitState;
import vn.phsms.visits.entity.WithoutAnesthesiaConsent;
import vn.phsms.visits.repository.PrescribedMedicineRepository;
import vn.phsms.visits.repository.SurgeryRepository;
import vn.phsms.visits.repository.VisitRepository;

/**
 * Visits with what their responses show, as the staff of their Clinic and Admins read them, and the history of a Pet,
 * as staff of every Clinic and Admins read it.
 */
@Service
public class NamedVisitService {

    private final VisitRepository visits;
    private final PrescribedMedicineRepository prescribedMedicines;
    private final SurgeryRepository surgeries;
    private final ClinicsFacade clinics;
    private final CustomersFacade customers;
    private final StaffFacade staff;

    NamedVisitService(
            VisitRepository visits,
            PrescribedMedicineRepository prescribedMedicines,
            SurgeryRepository surgeries,
            ClinicsFacade clinics,
            CustomersFacade customers,
            StaffFacade staff) {
        this.visits = visits;
        this.prescribedMedicines = prescribedMedicines;
        this.surgeries = surgeries;
        this.clinics = clinics;
        this.customers = customers;
        this.staff = staff;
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
     * history. Fails as {@link CustomersFacade#requirePet} does.
     */
    @Transactional(readOnly = true)
    public List<NamedVisit> ofPet(UUID petId) {
        customers.requirePet(petId);
        return withNames(visits.findWithAddendaByPetIdOrderByStartedAtDescIdDesc(petId));
    }

    /** This Visit with its Prescription, Surgeries and names, in the transaction that read it. */
    NamedVisit withNames(Visit visit) {
        return withNames(List.of(visit)).getFirst();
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
