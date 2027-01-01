package com.phs.notifications;

import static com.phs.billing.BillingApi.awaitInvoiceOfVisit;
import static com.phs.billing.BillingApi.requestOwnInvoices;
import static com.phs.clinics.ClinicsApi.createClinic;
import static com.phs.clinics.ClinicsApi.uniqueClinicName;
import static com.phs.customers.PetsApi.addOwnPet;
import static com.phs.customers.PetsApi.dog;
import static com.phs.notifications.NotificationsApi.registerDevice;
import static com.phs.notifications.NotificationsApi.uniquePushToken;
import static com.phs.visits.VisitsApi.completeVisit;
import static com.phs.visits.VisitsApi.recordWeight;
import static com.phs.visits.VisitsApi.startVisit;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.phs.notifications.push.PushMessage;
import com.phs.support.ApiTest;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.client.RestTestClient;

/** Every test starts with an open walk-in Visit of the dog Vàng, whose Customer is signed in to the app. */
class NotifyInvoiceReadyTest extends ApiTest {

    private final String pushToken = uniquePushToken();
    private String clinicName;
    private RestTestClient customerServiceStaff;
    private RestTestClient customer;
    private UUID visitId;

    @BeforeEach
    void startWalkInVisit() {
        clinicName = uniqueClinicName();
        var clinicId = createClinic(asFirstAdmin(), clinicName).id();
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Vàng"));
        var veterinarianId = createStaffMember("VETERINARIAN", clinicId).id();
        visitId = startVisit(customerServiceStaff, clinicId, petId, veterinarianId);
        recordWeight(customerServiceStaff, visitId, 4.35);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            ENGLISH    | Invoice ready      | The Invoice for Vàng's Visit at %s is ready. Open the app to see it.
            VIETNAMESE | Hóa đơn đã sẵn sàng | Hóa đơn cho lần khám của Vàng tại %s đã sẵn sàng. Mở ứng dụng để xem.
            """)
    void customer_is_notified_in_their_language_when_a_visit_is_completed(String language, String title, String body) {
        // given
        registerDevice(customer, pushToken, language);

        // when
        completeVisit(customerServiceStaff, visitId);

        // then
        await().untilAsserted(() -> assertThat(pushSender.sentTo(pushToken))
                .containsExactly(new PushMessage(title, body.formatted(clinicName))));
    }

    @Test
    void customer_can_read_the_invoice_when_the_notification_arrives() {
        // given
        registerDevice(customer, pushToken, "ENGLISH");
        var invoicesOnArrival = new AtomicReference<String>();
        pushSender.onArrival(
                pushToken,
                () -> invoicesOnArrival.set(
                        requestOwnInvoices(customer).returnResult(String.class).getResponseBody()));

        // when
        completeVisit(customerServiceStaff, visitId);

        // then
        await().untilAsserted(() -> assertThat(invoicesOnArrival.get()).contains(visitId.toString()));
        assertThat(pushSender.sentTo(pushToken)).hasSize(1);
    }

    @Test
    void customer_without_a_device_still_gets_the_invoice() {
        // given
        var withoutDevice = customer;

        // when
        completeVisit(customerServiceStaff, visitId);

        // then
        awaitInvoiceOfVisit(customerServiceStaff, visitId);
        requestOwnInvoices(withoutDevice)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[0].visitId")
                .isEqualTo(visitId.toString());
    }

    @Test
    void notification_that_failed_is_sent_once_after_firebase_recovers() {
        // given
        registerDevice(customer, pushToken, "ENGLISH");
        pushSender.fail(pushToken);
        completeVisit(customerServiceStaff, visitId);
        await().untilAsserted(
                        () -> assertThat(pushSender.attemptsFor(pushToken)).isEqualTo(1));

        // when
        pushSender.recover(pushToken);

        // then
        await().untilAsserted(() -> {
            clock.advance(Duration.ofMinutes(1));
            runJob("FailedEventRetry.retry");
            assertThat(pushSender.sentTo(pushToken)).isNotEmpty();
        });
        clock.advance(Duration.ofMinutes(1));
        runJob("FailedEventRetry.retry");
        assertThat(pushSender.sentTo(pushToken)).hasSize(1);
    }
}
