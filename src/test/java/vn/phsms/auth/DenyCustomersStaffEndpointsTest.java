package vn.phsms.auth;

import static vn.phsms.clinics.ClinicsApi.requestCreateClinic;
import static vn.phsms.staff.StaffApi.CURRENT_STAFF_MEMBER;
import static vn.phsms.staff.StaffApi.STAFF;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.phsms.support.ApiTest;

class DenyCustomersStaffEndpointsTest extends ApiTest {

    @ParameterizedTest
    @ValueSource(strings = {CURRENT_STAFF_MEMBER, STAFF})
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
        var response = requestCreateClinic(customer, "Clinic of a Customer");

        // then
        response.expectStatus().isForbidden().expectBody().jsonPath("$.code").isEqualTo("access-denied");
    }
}
