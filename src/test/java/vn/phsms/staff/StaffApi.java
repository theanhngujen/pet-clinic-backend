package vn.phsms.staff;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/** Requests to the staff endpoints that several tests share, also those of other modules. */
public final class StaffApi {

    public static final String STAFF = "/api/v1/staff";
    static final String STAFF_MEMBER = STAFF + "/{id}";
    public static final String CURRENT_STAFF_MEMBER = STAFF + "/me";

    private StaffApi() {}

    static ResponseSpec requestCreateStaffMember(RestTestClient client, String username, String role, UUID clinicId) {
        return client.post()
                .uri(STAFF)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", username, "password", "initial-password", "role", role, "clinicId", clinicId))
                .exchange();
    }

    public static ResponseSpec requestMoveStaffMember(
            RestTestClient client, UUID staffMemberId, UUID clinicId, long version) {
        return client.post()
                .uri(STAFF_MEMBER + "/move", staffMemberId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("clinicId", clinicId, "version", version))
                .exchange();
    }

    public static ResponseSpec requestDeactivateStaffMember(RestTestClient client, UUID staffMemberId) {
        return client.post().uri(STAFF_MEMBER + "/deactivate", staffMemberId).exchange();
    }

    public static ResponseSpec requestResetStaffPassword(
            RestTestClient client, UUID staffMemberId, String newPassword) {
        return client.post()
                .uri(STAFF_MEMBER + "/reset-password", staffMemberId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("password", newPassword))
                .exchange();
    }

    public static ResponseSpec requestChangeOwnPassword(
            RestTestClient client, String currentPassword, String newPassword) {
        return client.post()
                .uri(CURRENT_STAFF_MEMBER + "/change-password")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("currentPassword", currentPassword, "newPassword", newPassword))
                .exchange();
    }

    static ResponseSpec requestVeterinarians(RestTestClient customerServiceStaff, UUID clinicId) {
        return customerServiceStaff
                .get()
                .uri("/api/v1/clinics/{id}/veterinarians", clinicId)
                .exchange();
    }
}
