package vn.phsms.auth;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import vn.phsms.support.ApiTest;

class DenyCustomersStaffEndpointsTest extends ApiTest {

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/staff/me", "/api/v1/staff", "/api/v1/clinics"})
    void customer_is_denied_reading_staff_and_admin_endpoints(String path) {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));

        // when
        var response = customer.get().uri(path).exchange();

        // then
        response.expectStatus().isForbidden().expectBody().jsonPath("$.code").isEqualTo("access-denied");
    }

    @Test
    void customer_is_denied_creating_a_clinic() {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));

        // when
        var response = customer.post()
                .uri("/api/v1/clinics")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", "Clinic of a Customer", "address", "1 Le Loi, Ha Noi", "phone", "024 3825 0000"))
                .exchange();

        // then
        response.expectStatus().isForbidden().expectBody().jsonPath("$.code").isEqualTo("access-denied");
    }
}
