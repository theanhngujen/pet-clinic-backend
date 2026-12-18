package vn.phsms.customers;

import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.CustomersApi.nationalForm;
import static vn.phsms.customers.CustomersApi.requestCreateCustomer;
import static vn.phsms.customers.CustomersApi.requestFindCustomers;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.phsms.support.ApiTest;

class NormalisePhoneNumbersTest extends ApiTest {

    /**
     * Ways the same Vietnamese mobile number is written, with each {@code #} standing for the next digit of its 9-digit
     * national significant number.
     */
    @ParameterizedTest
    @ValueSource(
            strings = {
                "0#########",
                "0### ### ###",
                "0##.###.####",
                "0##-###-####",
                "+84#########",
                "+84 ## ### ####",
                "(+84) ###.###.###",
                "84#########",
                "0084#########",
                "+84 (0)## ### ####"
            })
    void customer_is_found_by_any_equivalent_format_of_their_phone_number(String format) {
        // given
        var phoneNumber = uniquePhoneNumber();
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var customerId = createCustomer(customerServiceStaff, "Hoàng Minh Tuấn", nationalForm(phoneNumber));

        // when
        var response = requestFindCustomers(customerServiceStaff, written(phoneNumber, format));

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(1)
                .jsonPath("$[0].id")
                .isEqualTo(customerId.toString())
                .jsonPath("$[0].phoneNumber")
                .isEqualTo(phoneNumber);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0### ### ###", "+84 ## ### ####", "84#########"})
    void second_customer_with_the_same_phone_number_in_another_format_is_rejected_with_duplicate_phone(String format) {
        // given
        var phoneNumber = uniquePhoneNumber();
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        requestCreateCustomer(customerServiceStaff, "Đỗ Thị Hương", phoneNumber)
                .expectStatus()
                .isCreated();

        // when
        var response = requestCreateCustomer(customerServiceStaff, "Đỗ Hương", written(phoneNumber, format));

        // then
        response.expectStatus().isEqualTo(409).expectBody().jsonPath("$.code").isEqualTo("duplicate-phone");
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345", "phone", "0901 234", "+84 90 123 4567 890", "1900 1234 56"})
    void customer_with_something_that_is_not_a_phone_number_is_rejected_with_invalid_phone_number(String notAPhone) {
        // given
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var response = requestCreateCustomer(customerServiceStaff, "Ngô Văn Nam", notAPhone);

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("invalid-phone-number");
    }

    /** The phone number, given in E.164 form, written in the format, each {@code #} standing for its next digit. */
    private static String written(String e164PhoneNumber, String format) {
        var digits = e164PhoneNumber.substring("+84".length());
        var written = new StringBuilder();
        var next = 0;
        for (var character : format.toCharArray()) {
            written.append(character == '#' ? digits.charAt(next++) : character);
        }
        return written.toString();
    }
}
