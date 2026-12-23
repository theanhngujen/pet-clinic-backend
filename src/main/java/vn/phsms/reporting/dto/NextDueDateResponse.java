package vn.phsms.reporting.dto;

import java.time.LocalDate;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A Pet's Next Due Date, a local date in Asia/Ho_Chi_Minh, with the Clinic that gave the Vaccination it comes from. The
 * Vaccine has the name it had then. {@code customerName} is null for a Customer who signed up in the app and has not
 * given it yet; {@code phoneNumber} is in E.164 form.
 */
public record NextDueDateResponse(
        LocalDate nextDueDate,
        UUID vaccineId,
        String vaccineName,
        UUID petId,
        String petName,
        UUID customerId,
        @Nullable String customerName,
        String phoneNumber,
        UUID clinicId,
        String clinicName) {}
