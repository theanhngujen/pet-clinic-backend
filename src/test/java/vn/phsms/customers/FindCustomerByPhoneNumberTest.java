package vn.phsms.customers;

import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.CustomersApi.requestFindCustomers;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import vn.phsms.support.ApiTest;

class FindCustomerByPhoneNumberTest extends ApiTest {

    @Test
    void customer_service_staff_of_any_clinic_finds_a_customer_by_phone_number() {
        // given
        var phoneNumber = uniquePhoneNumber();
        var customerId = createCustomer(asNewStaffMember("CUSTOMER_SERVICE_STAFF"), "Bùi Thanh Hà", phoneNumber);
        var customerServiceStaffOfAnotherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var response = requestFindCustomers(customerServiceStaffOfAnotherClinic, phoneNumber);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(1)
                .jsonPath("$[0].id")
                .isEqualTo(customerId.toString())
                .jsonPath("$[0].name")
                .isEqualTo("Bùi Thanh Hà")
                .jsonPath("$[0].hasCustomerAccount")
                .isEqualTo(false);
    }

    @Test
    void phone_number_of_no_customer_finds_no_customer() {
        // given
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var response = requestFindCustomers(customerServiceStaff, uniquePhoneNumber());

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.length()").isEqualTo(0);
    }

    @Test
    void customer_of_an_unknown_id_is_not_found_with_customer_not_found() {
        // given
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var response = customerServiceStaff
                .get()
                .uri(CustomersApi.CUSTOMER, UUID.randomUUID())
                .exchange();

        // then
        response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("customer-not-found");
    }
}
