package vn.phsms.shared;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** The local time of the Clinics, all of them in Vietnam. */
public final class ClinicTime {

    /** Opening Hours, Time Slots and dates without a time at every Clinic are local time in this zone. */
    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private ClinicTime() {}

    /** The first instant of this date at the Clinics. */
    public static Instant startOf(LocalDate date) {
        return date.atStartOfDay(ZONE).toInstant();
    }
}
