package vn.phsms.scheduling.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import vn.phsms.catalog.CatalogFacade;
import vn.phsms.clinics.BookingDay;
import vn.phsms.clinics.ClinicsFacade;
import vn.phsms.scheduling.entity.TimeSlot;

@Service
public class TimeSlotService {

    /** How many days after today a Time Slot may be booked: Closure Days further ahead may not be known yet. */
    private static final int MAX_DAYS_AHEAD = 60;

    private final ClinicsFacade clinics;
    private final CatalogFacade catalog;
    private final Clock clock;

    TimeSlotService(ClinicsFacade clinics, CatalogFacade catalog, Clock clock) {
        this.clinics = clinics;
        this.catalog = catalog;
        this.clock = clock.withZone(TimeSlot.ZONE);
    }

    /**
     * The Time Slots the Clinic offers for the Service Category on this date, earliest first. There are none when the
     * Clinic is closed or deactivated, the Service Category is deactivated or has no Slot Capacity there, or the date
     * is past or too far ahead. Fails with clinic-not-found or service-category-not-found when one does not exist.
     */
    public List<OfferedTimeSlot> offered(UUID clinicId, UUID serviceCategoryId, LocalDate date) {
        var day = clinics.bookingDay(clinicId, serviceCategoryId, date);
        var categoryActive = catalog.isServiceCategoryActive(serviceCategoryId);
        var now = LocalDateTime.now(clock);
        if (!categoryActive
                || !day.clinicActive()
                || day.closureDay()
                || day.slotCapacity() == 0
                || date.isAfter(now.toLocalDate().plusDays(MAX_DAYS_AHEAD))) {
            return List.of();
        }
        return day.openingHours().stream()
                .flatMap(hours -> timeSlotsWithin(date, hours))
                .filter(timeSlot -> timeSlot.startsAt().isAfter(now))
                .map(timeSlot -> new OfferedTimeSlot(timeSlot, day.slotCapacity()))
                .toList();
    }

    private static Stream<TimeSlot> timeSlotsWithin(LocalDate date, BookingDay.Hours hours) {
        var closesAt = date.atTime(hours.closesAt());
        return Stream.iterate(
                new TimeSlot(date.atTime(hours.opensAt())),
                timeSlot -> !timeSlot.endsAt().isAfter(closesAt),
                TimeSlot::next);
    }
}
