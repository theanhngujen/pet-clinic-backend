package vn.phsms.scheduling;

import java.time.LocalDateTime;
import java.util.UUID;

/** An Appointment that is still Booked. {@code startsAt} is the start of its Time Slot, in local time in Vietnam. */
public record BookedAppointment(UUID id, UUID customerId, UUID petId, UUID clinicId, LocalDateTime startsAt) {}
