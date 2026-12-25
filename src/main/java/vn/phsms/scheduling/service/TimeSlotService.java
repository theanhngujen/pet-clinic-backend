package vn.phsms.scheduling.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.catalog.CatalogFacade;
import vn.phsms.clinics.BookingDay;
import vn.phsms.clinics.ClinicsFacade;
import vn.phsms.scheduling.entity.SlotUsage;
import vn.phsms.scheduling.entity.TimeSlot;
import vn.phsms.scheduling.repository.SlotUsageRepository;
import vn.phsms.shared.Actor;
import vn.phsms.shared.ClinicTime;
import vn.phsms.shared.DomainException;
import vn.phsms.shared.Role;

@Service
public class TimeSlotService {

    /** How many days after today a Time Slot may be booked: Closure Days further ahead may not be known yet. */
    private static final int MAX_DAYS_AHEAD = 60;

    private final ClinicsFacade clinics;
    private final CatalogFacade catalog;
    private final SlotUsageRepository slotUsages;
    private final Clock clock;

    TimeSlotService(ClinicsFacade clinics, CatalogFacade catalog, SlotUsageRepository slotUsages, Clock clock) {
        this.clinics = clinics;
        this.catalog = catalog;
        this.slotUsages = slotUsages;
        this.clock = clock.withZone(ClinicTime.ZONE);
    }

    /**
     * The Time Slots the Clinic offers for the Service Category on this date, earliest first; a full one is among them
     * with no remaining capacity. There are none when the Clinic is closed or deactivated, the Service Category is
     * deactivated or has no Slot Capacity there, or the date is past or too far ahead. Fails as
     * {@link ClinicsFacade#bookingDay} and {@link CatalogFacade#isServiceCategoryActive} do. A Customer is refused a
     * Service Category that only staff book, as {@link CatalogFacade#requireServiceCategoryBookableByCustomers} does,
     * on every date, unless it or the Clinic is deactivated: phoning the Clinic would not help then.
     */
    @Transactional(readOnly = true)
    public List<OfferedTimeSlot> offered(Actor reader, UUID clinicId, UUID serviceCategoryId, LocalDate date) {
        var day = clinics.bookingDay(clinicId, serviceCategoryId, date);
        var categoryActive = catalog.isServiceCategoryActive(serviceCategoryId);
        if (!categoryActive || !day.clinicActive()) {
            return List.of();
        }
        if (reader.role() == Role.CUSTOMER) {
            catalog.requireServiceCategoryBookableByCustomers(serviceCategoryId);
        }
        var now = LocalDateTime.now(clock);
        var timeSlots = day.openingHours().stream()
                .flatMap(hours -> timeSlotsWithin(date, hours))
                .filter(timeSlot -> whyNotOffered(timeSlot, day, now).isEmpty())
                .toList();
        if (timeSlots.isEmpty()) {
            return List.of();
        }
        var placesTaken = slotUsages
                .findStartingWithin(
                        clinicId,
                        serviceCategoryId,
                        date.atStartOfDay(),
                        date.plusDays(1).atStartOfDay())
                .stream()
                .collect(Collectors.toMap(SlotUsage::timeSlot, SlotUsage::placesTaken));
        return timeSlots.stream()
                .map(timeSlot ->
                        new OfferedTimeSlot(timeSlot, remainingCapacity(day, placesTaken.getOrDefault(timeSlot, 0))))
                .toList();
    }

    /**
     * Checks that the Clinic offers this Time Slot for the Service Category, full or not, and returns the Slot Capacity
     * to take a place with. Fails with time-slot-not-offered and the reason when it does not, and as
     * {@link ClinicsFacade#requireActiveClinic} and {@link CatalogFacade#requireActiveServiceCategory} do.
     */
    @Transactional(readOnly = true)
    public int requireOffered(UUID clinicId, UUID serviceCategoryId, TimeSlot timeSlot) {
        clinics.requireActiveClinic(clinicId);
        catalog.requireActiveServiceCategory(serviceCategoryId);
        var day = clinics.bookingDay(
                clinicId, serviceCategoryId, timeSlot.startsAt().toLocalDate());
        whyNotOffered(timeSlot, day, LocalDateTime.now(clock)).ifPresent(reason -> {
            throw new DomainException(
                    "time-slot-not-offered",
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    "The Time Slot " + timeSlot.startsAt() + " is not offered: " + reason);
        });
        return day.slotCapacity();
    }

    /**
     * Takes one place in the Time Slot for an Appointment of the Service Category. Fails with slot-full when
     * {@code slotCapacity} places are taken already, also when Customers race for the last one.
     */
    @Transactional
    public void takePlace(UUID clinicId, UUID serviceCategoryId, TimeSlot timeSlot, int slotCapacity) {
        var taken = slotUsages.takePlace(clinicId, serviceCategoryId, timeSlot.startsAt(), slotCapacity);
        if (taken == 0) {
            throw new DomainException(
                    "slot-full",
                    HttpStatus.CONFLICT,
                    "The Time Slot " + timeSlot.startsAt() + " has no place left for the Service Category");
        }
    }

    /** Frees the place that an Appointment of the Service Category took in the Time Slot. */
    @Transactional
    public void freePlace(UUID clinicId, UUID serviceCategoryId, TimeSlot timeSlot) {
        slotUsages.freePlace(clinicId, serviceCategoryId, timeSlot.startsAt());
    }

    /** Why an active Clinic does not offer this Time Slot on that day for an active Service Category, if it doesn't. */
    private static Optional<String> whyNotOffered(TimeSlot timeSlot, BookingDay day, LocalDateTime now) {
        var date = timeSlot.startsAt().toLocalDate();
        if (!timeSlot.startsAt().isAfter(now)) {
            return Optional.of("it has already started");
        }
        if (date.isAfter(now.toLocalDate().plusDays(MAX_DAYS_AHEAD))) {
            return Optional.of("it is more than " + MAX_DAYS_AHEAD + " days after today");
        }
        if (!timeSlot.startsOnHalfHour()) {
            return Optional.of("it does not start on the hour or the half hour");
        }
        if (day.closureDay()) {
            return Optional.of("it is on a Closure Day of the Clinic");
        }
        if (day.openingHours().filter(hours -> isWithin(timeSlot, date, hours)).isEmpty()) {
            return Optional.of("it is outside the Opening Hours of the Clinic");
        }
        if (day.slotCapacity() == 0) {
            return Optional.of("the Clinic has no Slot Capacity for the Service Category");
        }
        return Optional.empty();
    }

    /** Never below zero: an Admin may lower the Slot Capacity below what is already booked. */
    private static int remainingCapacity(BookingDay day, int placesTaken) {
        return Math.max(0, day.slotCapacity() - placesTaken);
    }

    private static boolean isWithin(TimeSlot timeSlot, LocalDate date, BookingDay.Hours hours) {
        return !timeSlot.startsAt().isBefore(date.atTime(hours.opensAt()))
                && !timeSlot.endsAt().isAfter(date.atTime(hours.closesAt()));
    }

    private static Stream<TimeSlot> timeSlotsWithin(LocalDate date, BookingDay.Hours hours) {
        var closesAt = date.atTime(hours.closesAt());
        return Stream.iterate(
                new TimeSlot(date.atTime(hours.opensAt())),
                timeSlot -> !timeSlot.endsAt().isAfter(closesAt),
                TimeSlot::next);
    }
}
