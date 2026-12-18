package vn.phsms.auth;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import vn.phsms.support.ApiTest;
import vn.phsms.support.ProbeController;

class ReadCurrentActorTest extends ApiTest {

    @Test
    void signed_in_staff_member_acts_with_their_role_and_clinic() {
        // given
        var customerServiceStaff = createStaffMember("CUSTOMER_SERVICE_STAFF");
        var signedInStaff = signedIn(signIn(customerServiceStaff.username(), customerServiceStaff.password()));

        // when
        var response =
                signedInStaff.get().uri(ProbeController.CURRENT_ACTOR_PATH).exchange();

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.id")
                .isEqualTo(customerServiceStaff.id().toString())
                .jsonPath("$.role")
                .isEqualTo("CUSTOMER_SERVICE_STAFF")
                .jsonPath("$.clinicId")
                .isEqualTo(customerServiceStaff.clinicId().toString());
    }

    @Test
    void moved_staff_member_acts_for_the_new_clinic_on_their_next_request() {
        // given
        var veterinarian = createStaffMember("VETERINARIAN");
        var signedInVeterinarian = signedIn(signIn(veterinarian.username(), veterinarian.password()));
        var otherClinicId = createUniqueClinic();
        asFirstAdmin()
                .post()
                .uri("/api/v1/staff/{id}/move", veterinarian.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("clinicId", otherClinicId, "version", veterinarian.version()))
                .exchange()
                .expectStatus()
                .isOk();

        // when
        var response = signedInVeterinarian
                .get()
                .uri(ProbeController.CURRENT_ACTOR_PATH)
                .exchange();

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.clinicId").isEqualTo(otherClinicId.toString());
    }

    @Test
    void signed_in_admin_acts_for_no_clinic() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = admin.get().uri(ProbeController.CURRENT_ACTOR_PATH).exchange();

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.role")
                .isEqualTo("ADMIN")
                .jsonPath("$.clinicId")
                .isEmpty();
    }
}
