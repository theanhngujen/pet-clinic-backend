package vn.phsms.notifications.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import vn.phsms.notifications.entity.Language;
import vn.phsms.notifications.push.PushMessage;

/** The text of each notification in the languages of the app. */
final class NotificationText {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private NotificationText() {}

    static PushMessage appointmentReminder(
            Language language, String petName, String clinicName, LocalDateTime startsAt) {
        var time = TIME.format(startsAt);
        var date = DATE.format(startsAt);
        return switch (language) {
            case VIETNAMESE ->
                new PushMessage(
                        "Lịch hẹn ngày mai",
                        "%s có lịch hẹn tại %s lúc %s ngày %s.".formatted(petName, clinicName, time, date));
            case ENGLISH ->
                new PushMessage(
                        "Appointment tomorrow",
                        "%s has an Appointment at %s at %s on %s.".formatted(petName, clinicName, time, date));
        };
    }

    static PushMessage vaccinationReminder(
            Language language, String petName, String vaccineName, LocalDate nextDueDate) {
        var date = DATE.format(nextDueDate);
        return switch (language) {
            case VIETNAMESE ->
                new PushMessage(
                        "Sắp đến ngày tiêm vắc-xin",
                        "%s cần tiêm mũi %s tiếp theo vào ngày %s. Mở ứng dụng để đặt lịch hẹn."
                                .formatted(petName, vaccineName, date));
            case ENGLISH ->
                new PushMessage(
                        "Vaccination due soon",
                        "%s is due for its next dose of %s on %s. Open the app to book an Appointment."
                                .formatted(petName, vaccineName, date));
        };
    }

    static PushMessage invoiceReady(Language language, String petName, String clinicName) {
        return switch (language) {
            case VIETNAMESE ->
                new PushMessage(
                        "Hóa đơn đã sẵn sàng",
                        "Hóa đơn cho lần khám của %s tại %s đã sẵn sàng. Mở ứng dụng để xem."
                                .formatted(petName, clinicName));
            case ENGLISH ->
                new PushMessage(
                        "Invoice ready",
                        "The Invoice for %s's Visit at %s is ready. Open the app to see it."
                                .formatted(petName, clinicName));
        };
    }
}
