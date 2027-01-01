package com.phs.notifications.service;

import com.phs.visits.DueVaccination;
import org.jspecify.annotations.Nullable;

/** A Vaccination due soon whose Customer gets no reminder on a device, with what staff need to phone them. */
public record VaccinationCall(
        DueVaccination vaccination, @Nullable String customerName, String phoneNumber, String petName) {}
