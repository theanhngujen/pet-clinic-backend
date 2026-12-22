package vn.phsms.notifications.entity;

/** What a notification tells its Customer. One is sent at most once for each Appointment or Invoice it is about. */
public enum NotificationKind {
    APPOINTMENT_REMINDER,
    INVOICE_READY
}
