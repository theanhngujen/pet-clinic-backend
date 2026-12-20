package vn.phsms.scheduling.entity;

/** Where an Appointment is in its lifecycle. Booked and CheckedIn ones take a place in their Time Slot. */
public enum AppointmentState {
    BOOKED,
    CHECKED_IN,
    COMPLETED,
    CANCELLED,
    NO_SHOW
}
