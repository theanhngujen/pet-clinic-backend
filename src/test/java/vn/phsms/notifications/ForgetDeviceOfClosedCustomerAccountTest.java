package vn.phsms.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static vn.phsms.customers.CustomersApi.changePhoneNumber;
import static vn.phsms.customers.CustomersApi.currentCustomerId;
import static vn.phsms.notifications.NotificationsApi.registerDevice;
import static vn.phsms.notifications.NotificationsApi.requestRegisterDevice;
import static vn.phsms.notifications.NotificationsApi.uniquePushToken;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionTemplate;
import vn.phsms.customers.CustomerAccountClosed;

/** A device is forgotten shortly after the Customer Account closed; only the log shows when. */
@ExtendWith(OutputCaptureExtension.class)
class ForgetDeviceOfClosedCustomerAccountTest extends WithBookedAppointment {

    private final String pushToken = uniquePushToken();

    @Test
    void device_signed_in_with_the_old_phone_number_gets_no_more_notifications(CapturedOutput log) {
        // given
        registerDevice(customer, pushToken, "ENGLISH");
        var customerId = currentCustomerId(customer);
        clock.advance(Duration.ofSeconds(1));

        // when
        changePhoneNumber(asNewStaffMember("CUSTOMER_SERVICE_STAFF"), customerId, uniquePhoneNumber());

        // then
        await().untilAsserted(() -> assertThat(log).contains("Forgot 1 devices of Customer " + customerId));
        clock.set(EVENING_BEFORE);
        remindOfAppointments();
        assertThat(pushSender.sentTo(pushToken)).isEmpty();
    }

    /** Published by the test: the API cannot be made to deliver an event late, or twice. */
    @Test
    void closed_account_that_arrives_late_and_twice_keeps_the_device_the_customer_registered_again_since(
            CapturedOutput log,
            @Autowired ApplicationEventPublisher events,
            @Autowired TransactionTemplate transaction) {
        // given
        registerDevice(customer, pushToken, "ENGLISH");
        var customerId = currentCustomerId(customer);
        clock.advance(Duration.ofSeconds(1));
        var closed = new CustomerAccountClosed(UUID.randomUUID(), customerId, clock.instant());
        clock.advance(Duration.ofSeconds(1));
        registerDevice(customer, pushToken, "ENGLISH");

        // when
        transaction.executeWithoutResult(_ -> events.publishEvent(closed));
        transaction.executeWithoutResult(_ -> events.publishEvent(closed));

        // then
        await().untilAsserted(() -> assertThat(log.toString().split("Forgot 0 devices of Customer " + customerId, -1))
                .hasSize(3));
        clock.set(EVENING_BEFORE);
        remindOfAppointments();
        assertThat(pushSender.sentTo(pushToken)).hasSize(1);
    }

    /** The app may register the device with an access token from before the change. The clock runs meanwhile. */
    @RepeatedTest(value = 5, failureThreshold = 1)
    void devices_registered_during_the_change_are_refused_or_forgotten(CapturedOutput log) throws Exception {
        // given
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var customerIds = new ArrayList<UUID>();
        var requests = new ArrayList<Callable<String>>();
        for (var i = 0; i < 8; i++) {
            var changed = signedIn(signInCustomer(uniquePhoneNumber()));
            var changedId = currentCustomerId(changed);
            var device = Map.<String, Object>of("pushToken", uniquePushToken(), "language", "ENGLISH");
            customerIds.add(changedId);
            requests.add(() -> statusOf(requestRegisterDevice(changed, device)));
            requests.add(() -> {
                changePhoneNumber(customerServiceStaff, changedId, uniquePhoneNumber());
                return "";
            });
        }

        // when
        var results = whileTimePasses(() -> atOnce(requests));

        // then
        for (var i = 0; i < customerIds.size(); i++) {
            var forgotten = results.get(2 * i).equals("201 CREATED") ? 1 : 0;
            var expected = "Forgot " + forgotten + " devices of Customer " + customerIds.get(i);
            await().untilAsserted(() -> assertThat(log).contains(expected));
        }
    }
}
