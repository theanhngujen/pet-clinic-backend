package vn.phsms.notifications.service;

import org.jspecify.annotations.Nullable;
import vn.phsms.visits.DueVaccination;

/** A Vaccination due soon whose Customer gets no reminder on a device, with what staff need to phone them. */
public record VaccinationCall(
        DueVaccination vaccination, @Nullable String customerName, String phoneNumber, String petName) {}
