package vn.phsms.customers;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.CustomersApi.requestCreateCustomer;

import org.junit.jupiter.api.Test;
import vn.phsms.support.ApiTest;

class CreateCustomerAtFrontDeskTest extends ApiTest {

    @Test
    void customer_service_staff_creates_a_customer_with_a_name_and_phone_number_and_no_customer_account() {
        // given
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var phoneNumber = uniquePhoneNumber();

        // when
        var response = requestCreateCustomer(customerServiceStaff, "Phạm Văn Đức", phoneNumber);

        // then
        var location = response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo("Phạm Văn Đức")
                .jsonPath("$.phoneNumber")
                .isEqualTo(phoneNumber)
                .jsonPath("$.hasCustomerAccount")
                .isEqualTo(false)
                .returnResult()
                .getResponseHeaders()
                .getLocation();
        assertThat(location).isNotNull();
        customerServiceStaff
                .get()
                .uri(location)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo("Phạm Văn Đức")
                .jsonPath("$.phoneNumber")
                .isEqualTo(phoneNumber)
                .jsonPath("$.hasCustomerAccount")
                .isEqualTo(false);
    }

    @Test
    void second_customer_with_the_same_phone_number_is_rejected_with_duplicate_phone() {
        // given
        var phoneNumber = uniquePhoneNumber();
        requestCreateCustomer(asNewStaffMember("CUSTOMER_SERVICE_STAFF"), "Võ Thị Mai", phoneNumber)
                .expectStatus()
                .isCreated();
        var customerServiceStaffOfAnotherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var response = requestCreateCustomer(customerServiceStaffOfAnotherClinic, "Võ Mai", phoneNumber);

        // then
        response.expectStatus().isEqualTo(409).expectBody().jsonPath("$.code").isEqualTo("duplicate-phone");
    }

    @Test
    void customer_with_the_phone_number_of_a_customer_who_signed_up_in_the_app_is_rejected_with_duplicate_phone() {
        // given
        var phoneNumber = uniquePhoneNumber();
        signInCustomer(phoneNumber);

        // when
        var response = requestCreateCustomer(asNewStaffMember("CUSTOMER_SERVICE_STAFF"), "Đặng Quốc Bảo", phoneNumber);

        // then
        response.expectStatus().isEqualTo(409).expectBody().jsonPath("$.code").isEqualTo("duplicate-phone");
    }
}
