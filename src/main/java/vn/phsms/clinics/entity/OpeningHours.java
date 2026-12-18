package vn.phsms.clinics.entity;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.DayOfWeek;
import java.time.LocalTime;
import org.springframework.http.HttpStatus;
import vn.phsms.shared.DomainException;

/**
 * The hours a Clinic accepts Appointments on one day of the week, local time in Asia/Ho_Chi_Minh. The Clinic is open
 * from {@code opensAt} up to {@code closesAt}, which is later the same day.
 */
@Embeddable
public record OpeningHours(@Enumerated(EnumType.STRING) DayOfWeek dayOfWeek, LocalTime opensAt, LocalTime closesAt) {

    /**
     * Fails with opening-hours-end-before-start unless the Clinic closes after it opens, and with
     * opening-hours-not-on-half-hour unless both times fall on the hour or the half hour, where Time Slots start.
     */
    public OpeningHours {
        if (!closesAt.isAfter(opensAt)) {
            throw new DomainException(
                    "opening-hours-end-before-start",
                    HttpStatus.BAD_REQUEST,
                    "The Opening Hours of " + dayOfWeek + " must end after they start");
        }
        if (!onHalfHour(opensAt) || !onHalfHour(closesAt)) {
            throw new DomainException(
                    "opening-hours-not-on-half-hour",
                    HttpStatus.BAD_REQUEST,
                    "The Opening Hours of " + dayOfWeek + " must start and end on the hour or the half hour");
        }
    }

    private static boolean onHalfHour(LocalTime time) {
        return time.getMinute() % 30 == 0 && time.getSecond() == 0 && time.getNano() == 0;
    }
}
