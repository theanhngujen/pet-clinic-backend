package vn.phsms.customers;

import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.CustomersApi.requestCreateCustomer;
import static vn.phsms.customers.CustomersApi.requestCustomer;
import static vn.phsms.customers.CustomersApi.requestFindCustomers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
    void admin_finds_and_reads_the_customers_of_every_clinic_as_customer_service_staff_do() {
        // given
        var staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var staffOfAnotherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var phoneNumber = uniquePhoneNumber();
        var otherPhoneNumber = uniquePhoneNumber();
        var customerId = createCustomer(staffMember, "Mai Anh Thư", phoneNumber);
        var otherCustomerId = createCustomer(staffOfAnotherClinic, "Trịnh Văn Long", otherPhoneNumber);

        // when
        var found = requestFindCustomers(asFirstAdmin(), phoneNumber);
        var otherFound = requestFindCustomers(asFirstAdmin(), otherPhoneNumber);
        var read = requestCustomer(asFirstAdmin(), customerId);
        var otherRead = requestCustomer(asFirstAdmin(), otherCustomerId);

        // then
        expectSameRecords(found, requestFindCustomers(staffMember, phoneNumber));
        expectSameRecords(otherFound, requestFindCustomers(staffOfAnotherClinic, otherPhoneNumber));
        expectSameRecords(read, requestCustomer(staffMember, customerId));
        expectSameRecords(otherRead, requestCustomer(staffOfAnotherClinic, otherCustomerId));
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
