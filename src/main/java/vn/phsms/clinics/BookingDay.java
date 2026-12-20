package vn.phsms.clinics;

import java.time.LocalTime;
import java.util.Optional;

/**
 * What decides whether a Clinic accepts Appointments of one Service Category on one date.
 *
 * @param clinicActive false once the Clinic is deactivated
 * @param closureDay   whether the date is a Closure Day of the Clinic
 * @param openingHours the hours of that day of the week, or empty when the Clinic is closed on it
 * @param slotCapacity the most Appointments of the Service Category in one Time Slot; zero when it cannot be booked
 */
public record BookingDay(boolean clinicActive, boolean closureDay, Optional<Hours> openingHours, int slotCapacity) {

    /** From {@code opensAt} up to {@code closesAt}, later the same day; both on the hour or the half hour. */
    public record Hours(LocalTime opensAt, LocalTime closesAt) {}
}
