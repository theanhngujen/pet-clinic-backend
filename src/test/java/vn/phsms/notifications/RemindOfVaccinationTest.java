package vn.phsms.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.catalog.CatalogApi.uniqueVaccineName;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestMarkPet;
import static vn.phsms.notifications.NotificationsApi.registerDevice;
import static vn.phsms.notifications.NotificationsApi.uniquePushToken;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.notifications.push.PushMessage;

/** Every test starts with a Customer whose dog Vàng was vaccinated on 1 June and is due again on 1 July. */
class RemindOfVaccinationTest extends WithVaccinatingClinic {

    private String phoneNumber;
    private RestTestClient customer;
    private String pushToken;
    private UUID petId;

    @BeforeEach
    void vaccinatePet() {
        phoneNumber = uniquePhoneNumber();
        customer = signedIn(signInCustomer(phoneNumber));
        pushToken = uniquePushToken();
        petId = addOwnPet(customer, dog("Vàng"));
        vaccinateAt(clinicId, petId, vaccineId);
    }

    @Test
    void customer_is_reminded_once_three_days_before_the_next_due_date() {
        // given
        registerDevice(customer, pushToken, "ENGLISH");
        clock.set(THREE_DAYS_BEFORE);

        // when
        remindOfVaccinations();
        remindOfVaccinations();

        // then
        assertThat(pushSender.sentTo(pushToken))
                .containsExactly(new PushMessage(
                        "Vaccination due soon",
                        "Vàng is due for its next dose of " + vaccineName
                                + " on 01/07/2026. Open the app to book an Appointment."));
    }

    @Test
    void reminder_is_in_vietnamese_when_the_app_of_the_customer_is() {
        // given
        registerDevice(customer, pushToken, "VIETNAMESE");
        clock.set(THREE_DAYS_BEFORE);

        // when
        remindOfVaccinations();

        // then
        assertThat(pushSender.sentTo(pushToken))
                .containsExactly(new PushMessage(
                        "Sắp đến ngày tiêm vắc-xin",
                        "Vàng cần tiêm mũi " + vaccineName
                                + " tiếp theo vào ngày 01/07/2026. Mở ứng dụng để đặt lịch hẹn."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-06-27T16:59:59Z", "2026-06-28T01:59:59Z", "2026-07-02T02:00:00Z"})
    void customer_is_not_reminded_earlier_or_before_nine_in_the_morning_or_once_the_date_has_passed(Instant now) {
        // given
        registerDevice(customer, pushToken, "ENGLISH");
        clock.set(now);

        // when
        remindOfVaccinations();

        // then
        assertThat(pushSender.sentTo(pushToken)).isEmpty();
    }

    /** Registering a device takes them off the list of Customers whom staff phone. */
    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    void customer_who_registers_a_device_after_the_third_day_before_is_still_reminded_once(int daysLater) {
        // given
        clock.set(THREE_DAYS_BEFORE.plus(Duration.ofDays(daysLater)));
        registerDevice(signedIn(signInCustomer(phoneNumber)), pushToken, "ENGLISH");

        // when
        remindOfVaccinations();
        remindOfVaccinations();

        // then
        assertThat(pushSender.sentTo(pushToken)).hasSize(1);
    }

    @Test
    void customer_reminded_on_the_third_day_before_is_not_reminded_again_the_next_days() {
        // given
        registerDevice(customer, pushToken, "ENGLISH");
        clock.set(THREE_DAYS_BEFORE);
        remindOfVaccinations();

        // when
        clock.advance(Duration.ofDays(1));
        remindOfVaccinations();

        // then
        assertThat(pushSender.sentTo(pushToken)).hasSize(1);
    }

    @Test
    void of_two_vaccinations_at_the_same_instant_one_is_still_due() {
        // given
        registerDevice(customer, pushToken, "ENGLISH");
        vaccinateAt(clinicId, petId, vaccineId);
        clock.set(THREE_DAYS_BEFORE);

        // when
        remindOfVaccinations();

        // then
        assertThat(pushSender.sentTo(pushToken)).hasSize(1);
    }

    @Test
    void superseded_next_due_date_gets_no_reminder_but_the_later_one_does() {
        // given
        registerDevice(customer, pushToken, "ENGLISH");
        clock.advance(Duration.ofDays(7));
        vaccinateAt(createUniqueClinic(), petId, vaccineId);

        // when
        clock.set(THREE_DAYS_BEFORE);
        remindOfVaccinations();
        var sentForSuperseded = pushSender.sentTo(pushToken);
        clock.advance(Duration.ofDays(7));
        remindOfVaccinations();

        // then
        assertThat(sentForSuperseded).isEmpty();
        assertThat(pushSender.sentTo(pushToken))
                .singleElement()
                .extracting(PushMessage::body)
                .asString()
                .contains("08/07/2026");
    }

    @Test
    void later_vaccination_of_another_pet_or_vaccine_supersedes_nothing() {
        // given
        registerDevice(customer, pushToken, "ENGLISH");
        clock.advance(Duration.ofMinutes(1));
        vaccinateAt(clinicId, petId, createVaccineForDogs(uniqueVaccineName(), 60));
        vaccinateAt(clinicId, addOwnPet(signedInAs("CUSTOMER"), dog("Mực")), vaccineId);
        clock.set(THREE_DAYS_BEFORE);

        // when
        remindOfVaccinations();

        // then
        assertThat(pushSender.sentTo(pushToken)).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"mark-deceased", "mark-no-longer-owned"})
    void pet_that_is_no_longer_active_gets_no_reminder(String stateChange) {
        // given
        registerDevice(customer, pushToken, "ENGLISH");
        requestMarkPet(customer, petId, stateChange).expectStatus().isOk();
        clock.set(THREE_DAYS_BEFORE);

        // when
        remindOfVaccinations();

        // then
        assertThat(pushSender.sentTo(pushToken)).isEmpty();
    }

    @Test
    void failed_reminder_is_sent_by_the_next_run() {
        // given
        registerDevice(customer, pushToken, "ENGLISH");
        clock.set(THREE_DAYS_BEFORE);
        pushSender.fail(pushToken);

        // when
        remindOfVaccinations();
        pushSender.recover(pushToken);
        remindOfVaccinations();

        // then
        assertThat(pushSender.sentTo(pushToken)).hasSize(1);
    }
}
