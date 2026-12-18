package vn.phsms.customers;

import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.CustomersApi.requestCreateCustomer;
import static vn.phsms.customers.CustomersApi.requestFindCustomers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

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
    @ValueSource(strings = {"VETERINARIAN", "ADMIN", "CUSTOMER"})
    void only_customer_service_staff_find_customers_by_phone_number(String role) {
        // given
        var notCustomerServiceStaff = signedInAs(role);

        // when
        var response = requestFindCustomers(notCustomerServiceStaff, uniquePhoneNumber());

        // then
        response.expectStatus().isForbidden().expectBody().jsonPath("$.code").isEqualTo("access-denied");
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "ADMIN", "CUSTOMER"})
    void only_customer_service_staff_read_a_customer(String role) {
        // given
        var customerId = createCustomer(asNewStaffMember("CUSTOMER_SERVICE_STAFF"), "Mai Anh Thư", uniquePhoneNumber());
        var notCustomerServiceStaff = signedInAs(role);

        // when
        var response = notCustomerServiceStaff
                .get()
                .uri(CustomersApi.CUSTOMER, customerId)
                .exchange();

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

    private RestTestClient signedInAs(String role) {
        return switch (role) {
            case "ADMIN" -> asFirstAdmin();
            case "CUSTOMER" -> signedIn(signInCustomer(uniquePhoneNumber()));
            default -> asNewStaffMember(role);
        };
    }
}
