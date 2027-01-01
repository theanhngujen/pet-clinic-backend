package com.phs.auth;

import static com.phs.clinics.ClinicsApi.requestCreateClinic;
import static com.phs.staff.StaffApi.CURRENT_STAFF_MEMBER;
import static com.phs.staff.StaffApi.STAFF;

import com.phs.support.ApiTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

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
