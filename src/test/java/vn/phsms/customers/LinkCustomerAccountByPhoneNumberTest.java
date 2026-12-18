package vn.phsms.customers;

import static vn.phsms.customers.CustomersApi.CURRENT_CUSTOMER;
import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.CustomersApi.nationalForm;
import static vn.phsms.customers.CustomersApi.requestFindCustomers;

import org.junit.jupiter.api.Test;
import vn.phsms.support.ApiTest;

class LinkCustomerAccountByPhoneNumberTest extends ApiTest {

    @Test
    void firebase_sign_in_with_the_phone_number_of_a_front_desk_customer_attaches_to_them_and_keeps_their_data() {
        // given
        var phoneNumber = uniquePhoneNumber();
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var customerId = createCustomer(customerServiceStaff, "Lý Thu Trang", nationalForm(phoneNumber));

        // when
        var customer = signedIn(signInCustomer(phoneNumber));

        // then
        customer.get()
                .uri(CURRENT_CUSTOMER)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.id")
                .isEqualTo(customerId.toString())
                .jsonPath("$.name")
                .isEqualTo("Lý Thu Trang")
                .jsonPath("$.phoneNumber")
                .isEqualTo(phoneNumber)
                .jsonPath("$.hasCustomerAccount")
                .isEqualTo(true);
        requestFindCustomers(customerServiceStaff, phoneNumber)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(1)
                .jsonPath("$[0].id")
                .isEqualTo(customerId.toString())
                .jsonPath("$[0].hasCustomerAccount")
                .isEqualTo(true);
    }
}
