package vn.phsms.scheduling.service;

import java.util.UUID;

/** A CheckedIn Appointment and the Visit its check-in started. */
public record CheckedInAppointment(NamedAppointment appointment, UUID visitId) {}
