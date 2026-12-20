package vn.phsms.scheduling.service;

import vn.phsms.scheduling.entity.Appointment;

/** An Appointment with the current names of the records it refers to. */
public record NamedAppointment(
        Appointment appointment, String petName, String clinicName, String serviceCategoryName) {}
