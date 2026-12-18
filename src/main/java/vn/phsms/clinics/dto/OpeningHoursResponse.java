package vn.phsms.clinics.dto;

import java.util.List;
import java.util.UUID;
import vn.phsms.clinics.entity.Clinic;

/**
 * The Opening Hours of a Clinic: the days it is open, from Monday to Sunday; every other day is closed. Setting them
 * sends back the Clinic's {@code version}, which changing them increases.
 */
public record OpeningHoursResponse(UUID clinicId, List<OpeningHoursDay> days, long version) {

    public static OpeningHoursResponse of(Clinic clinic) {
        return new OpeningHoursResponse(
                clinic.id(),
                clinic.openingHours().stream().map(OpeningHoursDay::of).toList(),
                clinic.savedVersion());
    }
}
