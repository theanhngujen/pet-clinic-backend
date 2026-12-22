package vn.phsms.visits.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import vn.phsms.visits.service.VaccinationService.RecordedVaccination;

/**
 * A Vaccination of a Pet: when and where it was given, and the Vaccine with the name it had then. The Pet needs its
 * next dose on {@code nextDueDate}, a local date in Asia/Ho_Chi_Minh, unless it is {@code superseded}: a later
 * Vaccination of the same Vaccine was recorded, whose Next Due Date counts instead.
 */
public record VaccinationResponse(
        UUID id,
        UUID visitId,
        UUID clinicId,
        String clinicName,
        UUID vaccineId,
        String vaccineName,
        Instant vaccinatedAt,
        LocalDate nextDueDate,
        boolean superseded) {

    public static VaccinationResponse of(RecordedVaccination recorded) {
        var vaccination = recorded.vaccination();
        return new VaccinationResponse(
                vaccination.id(),
                vaccination.visitId(),
                recorded.clinicId(),
                recorded.clinicName(),
                vaccination.vaccineId(),
                vaccination.vaccineName(),
                vaccination.vaccinatedAt(),
                vaccination.nextDueDate(),
                recorded.superseded());
    }
}
