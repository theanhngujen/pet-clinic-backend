package vn.phsms.scheduling.service;

import org.jspecify.annotations.Nullable;
import vn.phsms.scheduling.entity.Appointment;

/**
 * An Appointment with the current names of the records it refers to. {@code customerName} is null for a Customer who
 * signed up in the app and has not given it yet.
 */
public record NamedAppointment(
        Appointment appointment,
        @Nullable String customerName,
        String petName,
        String clinicName,
        String serviceCategoryName) {}
