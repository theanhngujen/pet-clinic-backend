package vn.phsms.clinics.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import vn.phsms.clinics.entity.OpeningHours;

/**
 * The days a Clinic is open and their hours, with the Clinic's {@code version} the Admin last read. Every day of the
 * week left out is closed.
 */
public record SetOpeningHoursRequest(
        @NotNull List<@NotNull @Valid OpeningHoursDay> days,
        @NotNull Long version) {

    public List<OpeningHours> openingHours() {
        return days.stream().map(OpeningHoursDay::toOpeningHours).toList();
    }
}
