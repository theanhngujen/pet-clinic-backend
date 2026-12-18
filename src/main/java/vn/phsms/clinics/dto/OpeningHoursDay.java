package vn.phsms.clinics.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import java.time.DayOfWeek;
import java.time.LocalTime;
import vn.phsms.clinics.entity.OpeningHours;

/** The Opening Hours of one day of the week, as {@code HH:mm} local time in Asia/Ho_Chi_Minh. */
public record OpeningHoursDay(
        @NotNull DayOfWeek dayOfWeek,
        @NotNull @JsonFormat(pattern = "HH:mm") LocalTime opensAt,
        @NotNull @JsonFormat(pattern = "HH:mm") LocalTime closesAt) {

    public static OpeningHoursDay of(OpeningHours hours) {
        return new OpeningHoursDay(hours.dayOfWeek(), hours.opensAt(), hours.closesAt());
    }

    public OpeningHours toOpeningHours() {
        return new OpeningHours(dayOfWeek, opensAt, closesAt);
    }
}
