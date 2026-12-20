package vn.phsms.scheduling.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;
import vn.phsms.scheduling.service.OfferedTimeSlot;

/**
 * A Time Slot as the API shows it: {@code startsAt}, such as {@code 2026-12-20T09:00}, identifies it and is local time
 * in Asia/Ho_Chi_Minh.
 */
public record TimeSlotResponse(
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime startsAt, int remainingCapacity) {

    public static TimeSlotResponse of(OfferedTimeSlot offered) {
        return new TimeSlotResponse(offered.timeSlot().startsAt(), offered.remainingCapacity());
    }
}
