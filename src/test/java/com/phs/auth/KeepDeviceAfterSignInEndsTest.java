package com.phs.auth;

import static com.phs.auth.AuthApi.customerTokensIn;
import static com.phs.auth.AuthApi.requestCustomerRefresh;
import static com.phs.customers.PetsApi.addOwnPet;
import static com.phs.customers.PetsApi.dog;
import static com.phs.notifications.NotificationsApi.registerDevice;
import static com.phs.notifications.NotificationsApi.uniquePushToken;
import static com.phs.visits.VisitsApi.completeVisit;
import static com.phs.visits.VisitsApi.recordWeight;
import static com.phs.visits.VisitsApi.startVisit;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.phs.auth.AuthApi.Tokens;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Every test starts with a Customer who registered the device they are signed in on and has the dog Vàng. */
class KeepDeviceAfterSignInEndsTest extends WithSignIns {

    private final String pushToken = uniquePushToken();
    private Tokens customer;
    private UUID petId;

    @BeforeEach
    void registerDeviceOfNewCustomer() {
        customer = signInNewCustomerOnDevice();
        petId = addOwnPet(signedIn(customer.accessToken()), dog("Vàng"));
        registerDevice(signedIn(customer.accessToken()), pushToken, "VIETNAMESE");
    }

    @Test
    void customer_whose_sign_in_expired_still_gets_notifications() {
        // given
        clock.advance(Duration.ofDays(30));
        expectRefused(requestCustomerRefresh(api, customer.refreshToken()), 401, "invalid-refresh-token");

        // when
        completeVisitOfPet();

        // then
        await().untilAsserted(() -> assertThat(pushSender.sentTo(pushToken)).hasSize(1));
    }

    @Test
    void customer_whose_sign_in_was_revoked_still_gets_notifications() {
        // given
        var refreshed = customerTokensIn(requestCustomerRefresh(api, customer.refreshToken()));
        clock.advance(Duration.ofSeconds(31));
        requestCustomerRefresh(api, customer.refreshToken());
        expectRefused(requestCustomerRefresh(api, refreshed.refreshToken()), 401, "invalid-refresh-token");

        // when
        completeVisitOfPet();

        // then
        await().untilAsserted(() -> assertThat(pushSender.sentTo(pushToken)).hasSize(1));
    }

    private void completeVisitOfPet() {
        var clinicId = createUniqueClinic();
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        var veterinarianId = createStaffMember("VETERINARIAN", clinicId).id();
        var visitId = startVisit(customerServiceStaff, clinicId, petId, veterinarianId);
        recordWeight(customerServiceStaff, visitId, 4.35);
        completeVisit(customerServiceStaff, visitId);
    }
}
