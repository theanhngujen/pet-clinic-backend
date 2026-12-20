package vn.phsms.scheduling.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.catalog.CatalogFacade;
import vn.phsms.clinics.ClinicsFacade;
import vn.phsms.customers.CustomersFacade;
import vn.phsms.scheduling.entity.Appointment;
import vn.phsms.scheduling.entity.TimeSlot;
import vn.phsms.scheduling.repository.AppointmentRepository;
import vn.phsms.shared.Actor;
import vn.phsms.shared.DatabaseConstraint;
import vn.phsms.shared.DomainException;

/**
 * Appointments, as their Customer and the staff of their Clinic reach them. Another Customer's or another Clinic's
 * Appointment is not found for them. Only booking hints at one at another Clinic: pet-already-booked applies at every
 * Clinic.
 */
@Service
public class AppointmentService {

    private static final Logger log = LoggerFactory.getLogger(AppointmentService.class);
    /** The unique index that allows a Pet one Booked or CheckedIn Appointment per Time Slot. */
    private static final DatabaseConstraint PET_TIME_SLOT_CONSTRAINT =
            new DatabaseConstraint("appointment_pet_id_starts_at_key");

    /** How many past Appointments a page holds. */
    private static final int PAGE_SIZE = 20;

    private final AppointmentRepository appointments;
    private final TimeSlotService timeSlots;
    private final CustomersFacade customers;
    private final ClinicsFacade clinics;
    private final CatalogFacade catalog;
    private final Clock clock;

    AppointmentService(
            AppointmentRepository appointments,
            TimeSlotService timeSlots,
            CustomersFacade customers,
            ClinicsFacade clinics,
            CatalogFacade catalog,
            Clock clock) {
        this.appointments = appointments;
        this.timeSlots = timeSlots;
        this.customers = customers;
        this.clinics = clinics;
        this.catalog = catalog;
        this.clock = clock.withZone(TimeSlot.ZONE);
    }

    /** Books an Appointment for a Pet of the Customer of this Customer Account. */
    @Transactional
    public NamedAppointment bookOwn(
            UUID customerAccountId,
            UUID petId,
            UUID clinicId,
            UUID serviceCategoryId,
            TimeSlot timeSlot,
            @Nullable String note) {
        var customerId = customers.customerBookingFor(customerAccountId, petId);
        var appointment = book(customerId, petId, clinicId, serviceCategoryId, timeSlot, note);
        log.info("Customer {} booked Appointment {}", customerId, appointment.id());
        return withNames(List.of(appointment)).getFirst();
    }

    /**
     * Books an Appointment at this staff member's Clinic for a Pet of any Customer, by the same rules as in the app.
     * Fails with not-your-clinic when the Clinic is another one.
     */
    @Transactional
    public NamedAppointment bookAtClinic(
            Actor staffMember,
            UUID petId,
            UUID clinicId,
            UUID serviceCategoryId,
            TimeSlot timeSlot,
            @Nullable String note) {
        requireOwnClinic(staffMember, clinicId);
        var customerId = customers.customerOfActivePet(petId);
        var appointment = book(customerId, petId, clinicId, serviceCategoryId, timeSlot, note);
        log.info("Staff member {} booked Appointment {}", staffMember.id(), appointment.id());
        return withNames(List.of(appointment)).getFirst();
    }

    /**
     * Cancels an Appointment of this account's Customer and frees its place in the Time Slot. Fails with
     * appointment-not-found when there is none or it is another Customer's, with appointment-not-booked, and with
     * cancellation-window-closed less than 2 hours before the Time Slot.
     */
    @Transactional
    public NamedAppointment cancelOwn(UUID customerAccountId, UUID id) {
        var customerId = customers.customerIdOf(customerAccountId);
        var appointment = appointments
                .findById(id)
                .filter(found -> found.customerId().equals(customerId))
                .orElseThrow(() -> appointmentNotFound(id));
        appointment.cancelByCustomer(LocalDateTime.now(clock));
        var cancelled = saveCancelled(appointment);
        log.info("Customer {} cancelled Appointment {}", customerId, id);
        return withNames(List.of(cancelled)).getFirst();
    }

    /**
     * Cancels an Appointment of this staff member's Clinic for this reason and frees its place in the Time Slot. Fails
     * with appointment-not-found when there is none or it is at another Clinic, and with appointment-not-booked.
     */
    @Transactional
    public NamedAppointment cancelAtClinic(Actor staffMember, UUID id, String reason) {
        var appointment = appointments
                .findById(id)
                .filter(found -> found.clinicId().equals(staffMember.clinicId()))
                .orElseThrow(() -> appointmentNotFound(id));
        appointment.cancelByStaff(reason);
        var cancelled = saveCancelled(appointment);
        log.info("Staff member {} cancelled Appointment {}", staffMember.id(), id);
        return withNames(List.of(cancelled)).getFirst();
    }

    /** The Appointments of this account's Customer whose Time Slot has not started, earliest first, in every state. */
    @Transactional(readOnly = true)
    public List<NamedAppointment> upcomingOwn(UUID customerAccountId) {
        var customerId = customers.customerIdOf(customerAccountId);
        return withNames(appointments.findByCustomerIdAndStartsAtAfterOrderByStartsAtAscIdAsc(
                customerId, LocalDateTime.now(clock)));
    }

    /** One page, counted from zero, of the other Appointments of this account's Customer, latest first. */
    @Transactional(readOnly = true)
    public Page<NamedAppointment> pastOwn(UUID customerAccountId, int page) {
        var customerId = customers.customerIdOf(customerAccountId);
        var found = appointments.findByCustomerIdAndStartsAtLessThanEqualOrderByStartsAtDescIdDesc(
                customerId, LocalDateTime.now(clock), PageRequest.of(page, PAGE_SIZE));
        return new PageImpl<>(withNames(found.getContent()), found.getPageable(), found.getTotalElements());
    }

    /**
     * The Appointments of this staff member's Clinic on this date in every state, ordered by Time Slot and then by when
     * they were booked. Fails with not-your-clinic when the Clinic is another one.
     */
    @Transactional(readOnly = true)
    public List<NamedAppointment> onDateAtClinic(Actor staffMember, UUID clinicId, LocalDate date) {
        requireOwnClinic(staffMember, clinicId);
        return withNames(appointments.findAtClinicStartingWithin(
                clinicId, date.atStartOfDay(), date.plusDays(1).atStartOfDay()));
    }

    /** Books the Appointment and takes its place in the Time Slot, if the Clinic offers it and it is not full. */
    private Appointment book(
            UUID customerId,
            UUID petId,
            UUID clinicId,
            UUID serviceCategoryId,
            TimeSlot timeSlot,
            @Nullable String note) {
        var slotCapacity = timeSlots.requireOffered(clinicId, serviceCategoryId, timeSlot);
        var appointment =
                save(Appointment.book(customerId, petId, clinicId, serviceCategoryId, timeSlot, note, clock.instant()));
        timeSlots.takePlace(clinicId, serviceCategoryId, timeSlot, slotCapacity);
        return appointment;
    }

    /** Saves the new Appointment; fails with pet-already-booked when its Pet has another one in the same Time Slot. */
    private Appointment save(Appointment appointment) {
        try {
            // Flushed now, so the database refuses the second of two Appointments booked at once for the same Pet.
            return appointments.saveAndFlush(appointment);
        } catch (DataIntegrityViolationException e) {
            if (PET_TIME_SLOT_CONSTRAINT.isViolatedBy(e)) {
                throw new DomainException(
                        "pet-already-booked",
                        HttpStatus.CONFLICT,
                        "The Pet " + appointment.petId() + " already has an Appointment in this Time Slot",
                        e);
            }
            throw e;
        }
    }

    /** Saves the Cancelled Appointment and frees its place. */
    private Appointment saveCancelled(Appointment appointment) {
        // Flushed first, so of two cancellations at once only the one that is saved frees the place.
        var cancelled = appointments.saveAndFlush(appointment);
        timeSlots.freePlace(cancelled.clinicId(), cancelled.serviceCategoryId(), cancelled.timeSlot());
        return cancelled;
    }

    private static void requireOwnClinic(Actor staffMember, UUID clinicId) {
        if (!clinicId.equals(staffMember.clinicId())) {
            throw new DomainException(
                    "not-your-clinic",
                    HttpStatus.FORBIDDEN,
                    "Only the staff of the Clinic " + clinicId + " can reach its Appointments");
        }
    }

    private static DomainException appointmentNotFound(UUID id) {
        return new DomainException("appointment-not-found", HttpStatus.NOT_FOUND, "No Appointment has the id " + id);
    }

    private List<NamedAppointment> withNames(List<Appointment> found) {
        var customerNames = customers.customerNames(
                found.stream().map(Appointment::customerId).toList());
        var petNames = customers.petNames(found.stream().map(Appointment::petId).toList());
        var clinicNames =
                clinics.clinicNames(found.stream().map(Appointment::clinicId).toList());
        var serviceCategoryNames = catalog.serviceCategoryNames(
                found.stream().map(Appointment::serviceCategoryId).toList());
        return found.stream()
                .map(appointment -> new NamedAppointment(
                        appointment,
                        customerNames.get(appointment.customerId()),
                        petNames.get(appointment.petId()),
                        clinicNames.get(appointment.clinicId()),
                        serviceCategoryNames.get(appointment.serviceCategoryId())))
                .toList();
    }
}
