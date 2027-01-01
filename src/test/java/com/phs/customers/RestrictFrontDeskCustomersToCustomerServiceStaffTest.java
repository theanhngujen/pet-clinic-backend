package com.phs.customers;

import static com.phs.customers.CustomersApi.createCustomer;
import static com.phs.customers.CustomersApi.requestCreateCustomer;
import static com.phs.customers.CustomersApi.requestCustomer;
import static com.phs.customers.CustomersApi.requestFindCustomers;

import com.phs.support.ApiTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RestrictFrontDeskCustomersToCustomerServiceStaffTest extends ApiTest {

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "ADMIN", "CUSTOMER"})
    void only_customer_service_staff_create_customers(String role) {
        // given
        var notCustomerServiceStaff = signedInAs(role);

        // when
        var response = requestCreateCustomer(notCustomerServiceStaff, "Trịnh Văn Long", uniquePhoneNumber());

        // then
        response.expectStatus().isForbidden().expectBody().jsonPath("$.code").isEqualTo("access-denied");
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER"})
    void neither_veterinarians_nor_customers_find_customers_by_phone_number(String role) {
        // given
        var reader = signedInAs(role);

        // when
        var response = requestFindCustomers(reader, uniquePhoneNumber());

        // then
        response.expectStatus().isForbidden().expectBody().jsonPath("$.code").isEqualTo("access-denied");
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER"})
    void neither_veterinarians_nor_customers_read_a_customer(String role) {
        // given
        var customerId = createCustomer(asNewStaffMember("CUSTOMER_SERVICE_STAFF"), "Mai Anh Thư", uniquePhoneNumber());
        var reader = signedInAs(role);

        // when
        var response = requestCustomer(reader, customerId);

        // then
        response.expectStatus().isForbidden().expectBody().jsonPath("$.code").isEqualTo("access-denied");
    }

    @Test
    void request_without_access_token_cannot_find_customers() {
        // given
        var anonymous = api;

        // when
        var response = requestFindCustomers(anonymous, uniquePhoneNumber());

        // then
        response.expectStatus().isUnauthorized();
    }
}
