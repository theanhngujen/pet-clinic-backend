package vn.phsms.scheduling.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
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
import vn.phsms.shared.DomainException;

/** Appointments, as their Customer reaches them: only their own. */
@Service
public class AppointmentService {

    private static final Logger log = LoggerFactory.getLogger(AppointmentService.class);
    /** The unique index that allows a Pet one Booked or CheckedIn Appointment per Time Slot. */
    private static final String PET_TIME_SLOT_CONSTRAINT = "appointment_pet_id_starts_at_key";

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
        var slotCapacity = timeSlots.requireOffered(clinicId, serviceCategoryId, timeSlot);
        var appointment =
                save(Appointment.book(customerId, petId, clinicId, serviceCategoryId, timeSlot, note, clock.instant()));
        timeSlots.takePlace(clinicId, serviceCategoryId, timeSlot, slotCapacity);
        log.info("Customer {} booked Appointment {}", customerId, appointment.id());
        return withNames(List.of(appointment)).getFirst();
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

    /** Saves the new Appointment; fails with pet-already-booked when its Pet has another one in the same Time Slot. */
    private Appointment save(Appointment appointment) {
        try {
            // Flushed now, so the database refuses the second of two Appointments booked at once for the same Pet.
            return appointments.saveAndFlush(appointment);
        } catch (DataIntegrityViolationException e) {
            if (e.getCause() instanceof ConstraintViolationException violation
                    && PET_TIME_SLOT_CONSTRAINT.equals(violation.getConstraintName())) {
                throw new DomainException(
                        "pet-already-booked",
                        HttpStatus.CONFLICT,
                        "The Pet " + appointment.petId() + " already has an Appointment in this Time Slot",
                        e);
            }
            throw e;
        }
    }

    private List<NamedAppointment> withNames(List<Appointment> found) {
        var petNames = customers.petNames(found.stream().map(Appointment::petId).toList());
        var clinicNames =
                clinics.clinicNames(found.stream().map(Appointment::clinicId).toList());
        var serviceCategoryNames = catalog.serviceCategoryNames(
                found.stream().map(Appointment::serviceCategoryId).toList());
        return found.stream()
                .map(appointment -> new NamedAppointment(
                        appointment,
                        petNames.get(appointment.petId()),
                        clinicNames.get(appointment.clinicId()),
                        serviceCategoryNames.get(appointment.serviceCategoryId())))
                .toList();
    }
}
