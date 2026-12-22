package vn.phsms.notifications;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/** Requests to the device endpoints that several tests share, also those of other modules. */
public final class NotificationsApi {

    static final String OWN_DEVICES = "/api/v1/customers/me/devices";

    private static final String VACCINATION_CALLS = "/api/v1/clinics/{id}/vaccination-calls";

    private NotificationsApi() {}

    /** A push token no other test uses, so a test finds the notifications sent to its own devices. */
    public static String uniquePushToken() {
        return "push-token-" + UUID.randomUUID();
    }

    static ResponseSpec requestRegisterDevice(RestTestClient customer, Map<String, Object> device) {
        return customer.post()
                .uri(OWN_DEVICES)
                .contentType(MediaType.APPLICATION_JSON)
                .body(device)
                .exchange();
    }

    /**
     * Registers the device with this push token for the signed-in Customer, whose app is in this language, and returns
     * the id of the device, failing the test if it is refused.
     */
    public static UUID registerDevice(RestTestClient customer, String pushToken, String language) {
        return requestRegisterDevice(customer, Map.of("pushToken", pushToken, "language", language))
                .expectStatus()
                .isCreated()
                .returnResult(Identified.class)
                .getResponseBody()
                .id();
    }

    static ResponseSpec requestUnregisterDevice(RestTestClient customer, UUID deviceId) {
        return customer.delete().uri(OWN_DEVICES + "/{id}", deviceId).exchange();
    }

    static ResponseSpec requestVaccinationCalls(RestTestClient staffMember, UUID clinicId) {
        return staffMember.get().uri(VACCINATION_CALLS, clinicId).exchange();
    }

    /** The id of a device. */
    private record Identified(UUID id) {}
}
