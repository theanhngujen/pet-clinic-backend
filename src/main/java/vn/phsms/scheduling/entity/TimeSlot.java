package vn.phsms.scheduling.entity;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** A 30-minute period within a Clinic's Opening Hours, named by its start in local time in Asia/Ho_Chi_Minh. */
public record TimeSlot(LocalDateTime startsAt) {

    private static final Duration LENGTH = Duration.ofMinutes(30);

    /** Opening Hours and Time Slots of every Clinic are local time in this zone. */
    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    /** Whether it starts on the hour or the half hour, as every Time Slot a Clinic offers does. */
    public boolean startsOnHalfHour() {
        return startsAt.getMinute() % 30 == 0 && startsAt.getSecond() == 0 && startsAt.getNano() == 0;
    }

    public LocalDateTime endsAt() {
        return startsAt.plus(LENGTH);
    }

    /** The Time Slot that starts when this one ends. */
    public TimeSlot next() {
        return new TimeSlot(endsAt());
    }
}
