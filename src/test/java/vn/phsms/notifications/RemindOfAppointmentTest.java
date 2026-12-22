package vn.phsms.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestMarkPet;
import static vn.phsms.notifications.NotificationsApi.registerDevice;
import static vn.phsms.notifications.NotificationsApi.uniquePushToken;
import static vn.phsms.scheduling.SchedulingApi.bookAppointment;
import static vn.phsms.scheduling.SchedulingApi.requestCancelOwnAppointment;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.phsms.notifications.push.PushMessage;

class RemindOfAppointmentTest extends WithBookedAppointment {

    @Test
    void customer_is_reminded_once_the_evening_before_their_appointment() {
        // given
        var pushToken = uniquePushToken();
        registerDevice(customer, pushToken, "ENGLISH");
        clock.set(EVENING_BEFORE);

        // when
        remindOfAppointments();
        remindOfAppointments();

        // then
        assertThat(pushSender.sentTo(pushToken))
                .containsExactly(new PushMessage(
                        "Appointment tomorrow",
                        "Vàng has an Appointment at " + clinicName + " at 08:00 on 02/06/2026."));
    }

    @Test
    void reminder_is_in_vietnamese_when_the_app_of_the_customer_is() {
        // given
        var pushToken = uniquePushToken();
        registerDevice(customer, pushToken, "VIETNAMESE");
        clock.set(EVENING_BEFORE);

        // when
        remindOfAppointments();

        // then
        assertThat(pushSender.sentTo(pushToken))
                .containsExactly(new PushMessage(
                        "Lịch hẹn ngày mai", "Vàng có lịch hẹn tại " + clinicName + " lúc 08:00 ngày 02/06/2026."));
    }

    @Test
    void customer_is_not_reminded_before_the_evening_or_two_days_ahead() {
        // given
        var pushToken = uniquePushToken();
        registerDevice(customer, pushToken, "ENGLISH");

        // when
        clock.set(EVENING_BEFORE.minus(Duration.ofDays(1)));
        remindOfAppointments();
        clock.set(EVENING_BEFORE.minusSeconds(1));
        remindOfAppointments();

        // then
        assertThat(pushSender.sentTo(pushToken)).isEmpty();
    }

    @Test
    void cancelled_appointment_gets_no_reminder() {
        // given
        var pushToken = uniquePushToken();
        registerDevice(customer, pushToken, "ENGLISH");
        requestCancelOwnAppointment(customer, appointmentId).expectStatus().isOk();
        clock.set(EVENING_BEFORE);

        // when
        remindOfAppointments();

        // then
        assertThat(pushSender.sentTo(pushToken)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"mark-deceased", "mark-no-longer-owned"})
    void appointment_of_a_pet_that_is_no_longer_active_gets_no_reminder(String stateChange) {
        // given
        var pushToken = uniquePushToken();
        registerDevice(customer, pushToken, "ENGLISH");
        requestMarkPet(customer, petId, stateChange).expectStatus().isOk();
        clock.set(EVENING_BEFORE);

        // when
        remindOfAppointments();

        // then
        assertThat(pushSender.sentTo(pushToken)).isEmpty();
    }

    /** The Appointments are handled earliest first, so the one without a device comes first. */
    @Test
    void customer_without_a_device_causes_no_error_and_holds_up_no_other_reminder() {
        // given
        var customerWithDevice = signedIn(signInCustomer(uniquePhoneNumber()));
        var pushToken = uniquePushToken();
        registerDevice(customerWithDevice, pushToken, "ENGLISH");
        var anotherPetId = addOwnPet(customerWithDevice, dog("Mực"));
        bookAppointment(customerWithDevice, anotherPetId, clinicId, grooming, "2026-06-02T08:30");
        clock.set(EVENING_BEFORE);

        // when
        remindOfAppointments();

        // then
        assertThat(pushSender.sentTo(pushToken))
                .extracting(PushMessage::body)
                .containsExactly("Mực has an Appointment at " + clinicName + " at 08:30 on 02/06/2026.");
    }

    @Test
    void failed_reminder_holds_up_no_other_and_is_sent_by_the_next_run() {
        // given
        var pushToken = uniquePushToken();
        registerDevice(customer, pushToken, "ENGLISH");
        var anotherCustomer = signedIn(signInCustomer(uniquePhoneNumber()));
        var anotherPushToken = uniquePushToken();
        registerDevice(anotherCustomer, anotherPushToken, "ENGLISH");
        var anotherPetId = addOwnPet(anotherCustomer, dog("Mực"));
        bookAppointment(anotherCustomer, anotherPetId, clinicId, grooming, "2026-06-02T08:30");
        clock.set(EVENING_BEFORE);
        pushSender.fail(pushToken);

        // when
        remindOfAppointments();
        pushSender.recover(pushToken);
        remindOfAppointments();
        remindOfAppointments();

        // then
        assertThat(pushSender.attemptsFor(pushToken)).isEqualTo(2);
        assertThat(pushSender.sentTo(pushToken)).hasSize(1);
        assertThat(pushSender.sentTo(anotherPushToken)).hasSize(1);
    }

    @Test
    void device_the_app_was_uninstalled_from_is_sent_nothing_more() {
        // given
        var pushToken = uniquePushToken();
        registerDevice(customer, pushToken, "ENGLISH");
        bookAppointment(customer, addOwnPet(customer, dog("Mực")), clinicId, grooming, "2026-06-02T08:30");
        clock.set(EVENING_BEFORE);
        pushSender.uninstallApp(pushToken);

        // when
        remindOfAppointments();
        remindOfAppointments();

        // then
        assertThat(pushSender.attemptsFor(pushToken)).isEqualTo(1);
    }

    @Test
    void customer_who_registers_a_new_device_after_the_former_was_unreachable_is_still_reminded() {
        // given
        var pushToken = uniquePushToken();
        registerDevice(customer, pushToken, "ENGLISH");
        clock.set(EVENING_BEFORE);
        pushSender.uninstallApp(pushToken);
        remindOfAppointments();
        var newPushToken = uniquePushToken();
        registerDevice(signedIn(signInCustomer(phoneNumber)), newPushToken, "ENGLISH");

        // when
        remindOfAppointments();

        // then
        assertThat(pushSender.sentTo(newPushToken)).hasSize(1);
    }

    /** A run reads the Appointments once, so a longer one would remind of more that were cancelled meanwhile. */
    @Test
    void slow_run_leaves_the_remaining_reminders_to_the_next_one() {
        // given
        var pushToken = uniquePushToken();
        registerDevice(customer, pushToken, "ENGLISH");
        var laterCustomer = signedIn(signInCustomer(uniquePhoneNumber()));
        var laterPushToken = uniquePushToken();
        registerDevice(laterCustomer, laterPushToken, "ENGLISH");
        bookAppointment(laterCustomer, addOwnPet(laterCustomer, dog("Mực")), clinicId, grooming, "2026-06-02T08:30");
        clock.set(EVENING_BEFORE);
        pushSender.onArrival(pushToken, () -> clock.advance(Duration.ofMinutes(2)));

        // when
        remindOfAppointments();
        var sentByFirstRun = pushSender.sentTo(laterPushToken);
        remindOfAppointments();

        // then
        assertThat(pushSender.sentTo(pushToken)).hasSize(1);
        assertThat(sentByFirstRun).isEmpty();
        assertThat(pushSender.sentTo(laterPushToken)).hasSize(1);
    }
}
