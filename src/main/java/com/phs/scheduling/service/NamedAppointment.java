package com.phs.scheduling.service;

import com.phs.scheduling.entity.Appointment;
import org.jspecify.annotations.Nullable;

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
