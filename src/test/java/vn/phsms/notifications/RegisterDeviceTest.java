package vn.phsms.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static vn.phsms.notifications.NotificationsApi.registerDevice;
import static vn.phsms.notifications.NotificationsApi.requestRegisterDevice;
import static vn.phsms.notifications.NotificationsApi.requestUnregisterDevice;
import static vn.phsms.notifications.NotificationsApi.uniquePushToken;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Which device a Customer has registered shows in where the reminder of their Appointment goes. */
class RegisterDeviceTest extends WithBookedAppointment {

    private final String pushToken = uniquePushToken();

    @Test
    void registered_device_is_answered_with_its_id_and_language_but_not_its_push_token() {
        // given
        var device = Map.<String, Object>of("pushToken", pushToken, "language", "VIETNAMESE");

        // when
        var response = requestRegisterDevice(customer, device);

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.id")
                .isNotEmpty()
                .jsonPath("$.language")
                .isEqualTo("VIETNAMESE")
                .jsonPath("$.pushToken")
                .doesNotExist();
    }

    @Test
    void unregistered_device_gets_no_notifications() {
        // given
        var deviceId = registerDevice(customer, pushToken, "ENGLISH");

        // when
        var response = requestUnregisterDevice(customer, deviceId);

        // then
        response.expectStatus().isNoContent();
        assertThat(remindersSentTo(pushToken)).isZero();
    }

    @Test
    void unregistering_a_device_twice_is_no_error() {
        // given
        var deviceId = registerDevice(customer, pushToken, "ENGLISH");
        requestUnregisterDevice(customer, deviceId).expectStatus().isNoContent();

        // when
        var response = requestUnregisterDevice(customer, deviceId);

        // then
        response.expectStatus().isNoContent();
    }

    @Test
    void customer_gets_notifications_only_on_the_device_they_registered_last() {
        // given
        registerDevice(customer, pushToken, "ENGLISH");
        var newPushToken = uniquePushToken();

        // when
        registerDevice(customer, newPushToken, "ENGLISH");

        // then
        assertThat(remindersSentTo(pushToken)).isZero();
        assertThat(pushSender.sentTo(newPushToken)).hasSize(1);
    }

    @Test
    void signing_out_on_the_former_device_keeps_the_current_one_registered() {
        // given
        var formerDeviceId = registerDevice(customer, pushToken, "ENGLISH");
        var newPushToken = uniquePushToken();
        registerDevice(customer, newPushToken, "ENGLISH");

        // when
        var response = requestUnregisterDevice(customer, formerDeviceId);

        // then
        response.expectStatus().isNoContent();
        assertThat(remindersSentTo(newPushToken)).isEqualTo(1);
    }

    @Test
    void device_another_customer_signs_in_on_gets_no_notifications_of_the_former_customer() {
        // given
        registerDevice(customer, pushToken, "ENGLISH");
        var anotherCustomer = signedIn(signInCustomer(uniquePhoneNumber()));

        // when
        registerDevice(anotherCustomer, pushToken, "ENGLISH");

        // then
        assertThat(remindersSentTo(pushToken)).isZero();
    }

    @Test
    void customer_cannot_unregister_the_device_of_another_customer() {
        // given
        var deviceId = registerDevice(customer, pushToken, "ENGLISH");
        var anotherCustomer = signedIn(signInCustomer(uniquePhoneNumber()));

        // when
        requestUnregisterDevice(anotherCustomer, deviceId);

        // then
        assertThat(remindersSentTo(pushToken)).isEqualTo(1);
    }

    @Test
    void registering_the_same_device_again_keeps_its_id_and_reports_the_new_language() {
        // given
        var deviceId = registerDevice(customer, pushToken, "ENGLISH");

        // when
        var deviceIdAfterwards = registerDevice(customer, pushToken, "VIETNAMESE");

        // then
        assertThat(deviceIdAfterwards).isEqualTo(deviceId);
        assertThat(remindersSentTo(pushToken)).isEqualTo(1);
        assertThat(pushSender.sentTo(pushToken).getFirst().title()).isEqualTo("Lịch hẹn ngày mai");
    }

    /** The app may register at sign-in and again when Firebase renews its push token, at the same moment. */
    @Test
    void registrations_of_one_device_at_once_all_succeed() throws Exception {
        // given
        Callable<String> registration =
                () -> requestRegisterDevice(customer, Map.of("pushToken", pushToken, "language", "ENGLISH"))
                        .returnResult(String.class)
                        .getStatus()
                        .toString();

        // when
        var statuses = atOnce(Collections.nCopies(8, registration));

        // then
        assertThat(statuses).containsOnly("201 CREATED");
        assertThat(remindersSentTo(pushToken)).isEqualTo(1);
    }

    @ParameterizedTest
    @MethodSource
    void refuses_a_device_without_a_usable_push_token_or_language(Map<String, Object> device, String code) {
        // given
        var signedInCustomer = customer;

        // when
        var response = requestRegisterDevice(signedInCustomer, device);

        // then
        expectRefused(response, 400, code);
    }

    static Stream<Arguments> refuses_a_device_without_a_usable_push_token_or_language() {
        return Stream.of(
                arguments(Map.of("language", "ENGLISH"), "validation-failed"),
                arguments(Map.of("pushToken", "", "language", "ENGLISH"), "validation-failed"),
                arguments(Map.of("pushToken", "push token", "language", "ENGLISH"), "validation-failed"),
                arguments(Map.of("pushToken", "x".repeat(1025), "language", "ENGLISH"), "validation-failed"),
                arguments(Map.of("pushToken", "push-token"), "validation-failed"),
                arguments(Map.of("pushToken", "push-token", "language", "FRENCH"), "malformed-request"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void only_customers_register_and_unregister_devices(String role) {
        // given
        var notACustomer = signedInAs(role);

        // when
        var registration = requestRegisterDevice(notACustomer, Map.of("pushToken", pushToken, "language", "ENGLISH"));
        var unregistration = requestUnregisterDevice(notACustomer, UUID.randomUUID());

        // then
        expectForbidden(registration);
        expectForbidden(unregistration);
    }

    /** Sends the reminder of the Customer's Appointment and counts the notifications on the device with this token. */
    private int remindersSentTo(String token) {
        clock.set(EVENING_BEFORE);
        remindOfAppointments();
        return pushSender.sentTo(token).size();
    }
}
