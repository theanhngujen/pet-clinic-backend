package vn.phsms.visits;

import java.time.LocalDate;
import java.util.UUID;

/**
 * A Vaccination whose Next Due Date is not superseded: the Pet needs its next dose of the Vaccine, by the name it had
 * then, on {@code nextDueDate}, a local date in Vietnam. {@code clinicId} is the Clinic that gave it.
 */
public record DueVaccination(
        UUID id, UUID clinicId, UUID customerId, UUID petId, String vaccineName, LocalDate nextDueDate) {}
