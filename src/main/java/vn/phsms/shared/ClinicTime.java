package vn.phsms.shared;

import java.time.ZoneId;

/** The local time of the Clinics, all of them in Vietnam. */
public final class ClinicTime {

    /** Opening Hours, Time Slots and dates without a time at every Clinic are local time in this zone. */
    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private ClinicTime() {}
}
