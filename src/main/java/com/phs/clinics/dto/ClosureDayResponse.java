package com.phs.clinics.dto;

import com.phs.clinics.entity.ClosureDay;
import java.time.LocalDate;
import java.util.UUID;

/** A date on which the Clinic accepts no Appointments. */
public record ClosureDayResponse(UUID clinicId, LocalDate date) {

    public static ClosureDayResponse of(ClosureDay closureDay) {
        return new ClosureDayResponse(closureDay.clinicId(), closureDay.date());
    }
}
