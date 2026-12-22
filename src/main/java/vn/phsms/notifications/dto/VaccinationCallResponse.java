package vn.phsms.notifications.dto;

import java.time.LocalDate;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.notifications.service.VaccinationCall;

/**
 * A Next Due Date to phone the Customer about. {@code customerName} is null for a Customer who signed up in the app and
 * has not given it yet; {@code phoneNumber} is in E.164 form. The Vaccine has the name it had at the Vaccination, and
 * {@code nextDueDate} is a local date in Asia/Ho_Chi_Minh.
 */
public record VaccinationCallResponse(
        UUID vaccinationId,
        UUID customerId,
        @Nullable String customerName,
        String phoneNumber,
        UUID petId,
        String petName,
        String vaccineName,
        LocalDate nextDueDate) {

    public static VaccinationCallResponse of(VaccinationCall call) {
        var vaccination = call.vaccination();
        return new VaccinationCallResponse(
                vaccination.id(),
                vaccination.customerId(),
                call.customerName(),
                call.phoneNumber(),
                vaccination.petId(),
                call.petName(),
                vaccination.vaccineName(),
                vaccination.nextDueDate());
    }
}
