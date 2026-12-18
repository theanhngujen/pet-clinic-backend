package vn.phsms.clinics.dto;

import java.time.LocalDate;
import java.util.UUID;
import vn.phsms.clinics.entity.ClosureDay;

/** A date on which the Clinic accepts no Appointments. */
public record ClosureDayResponse(UUID clinicId, LocalDate date) {

    public static ClosureDayResponse of(ClosureDay closureDay) {
        return new ClosureDayResponse(closureDay.clinicId(), closureDay.date());
    }
}
