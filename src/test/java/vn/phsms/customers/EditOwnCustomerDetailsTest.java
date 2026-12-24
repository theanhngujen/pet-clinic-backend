package vn.phsms.customers;

import static vn.phsms.customers.CustomersApi.CURRENT_CUSTOMER;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;

class EditOwnCustomerDetailsTest extends ApiTest {

    @Test
    void customer_edits_their_name_and_contact_details_and_sees_them() {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var version = currentVersion(customer);

        // when
        var response = requestEdit(
                customer,
                Map.of(
                        "name", "Nguyễn Thị Lan",
                        "email", "lan@example.com",
                        "address", "12 Hàng Bài, Hoàn Kiếm, Hà Nội",
                        "version", version));

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.name").isEqualTo("Nguyễn Thị Lan");
        customer.get()
                .uri(CURRENT_CUSTOMER)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo("Nguyễn Thị Lan")
                .jsonPath("$.email")
                .isEqualTo("lan@example.com")
                .jsonPath("$.address")
                .isEqualTo("12 Hàng Bài, Hoàn Kiếm, Hà Nội");
    }

    @Test
    void customer_cannot_change_their_phone_number() {
        // given
        var phoneNumber = uniquePhoneNumber();
        var customer = signedIn(signInCustomer(phoneNumber));
        var edit = new HashMap<String, Object>();
        edit.put("name", "Trần Văn Minh");
        edit.put("phoneNumber", uniquePhoneNumber());
        edit.put("version", currentVersion(customer));

        // when
        var response = requestEdit(customer, edit);

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("malformed-request");
        customer.get()
                .uri(CURRENT_CUSTOMER)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.phoneNumber")
                .isEqualTo(phoneNumber);
    }

    @Test
    void contact_details_left_out_are_cleared() {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        requestEdit(
                        customer,
                        Map.of(
                                "name", "Lê Hoa",
                                "email", "hoa@example.com",
                                "address", "1 Lê Lợi",
                                "version", currentVersion(customer)))
                .expectStatus()
                .isOk();

        // when
        var response = requestEdit(customer, Map.of("name", "Lê Hoa", "version", currentVersion(customer)));

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.email")
                .isEmpty()
                .jsonPath("$.address")
                .isEmpty();
    }

    @Test
    void edit_without_a_name_is_refused_as_validation_failed() {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));

        // when
        var response = requestEdit(customer, Map.of("name", " ", "version", currentVersion(customer)));

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("validation-failed");
    }

    @Test
    void edit_based_on_an_outdated_version_is_refused_with_concurrent_modification() {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var readVersion = currentVersion(customer);
        requestEdit(customer, Map.of("name", "First edit", "version", readVersion))
                .expectStatus()
                .isOk();

        // when
        var response = requestEdit(customer, Map.of("name", "Second edit", "version", readVersion));

        // then
        response.expectStatus().isEqualTo(409).expectBody().jsonPath("$.code").isEqualTo("concurrent-modification");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void staff_cannot_edit_customer_details_as_the_customer(String role) {
        // given
        var staffMember = signedInAs(role);

        // when
        var response = requestEdit(staffMember, Map.of("name", "Trần Văn Minh", "version", 0));

        // then
        expectForbidden(response);
    }

    private static ResponseSpec requestEdit(RestTestClient customer, Map<String, Object> edit) {
        return customer.put()
                .uri(CURRENT_CUSTOMER)
                .contentType(MediaType.APPLICATION_JSON)
                .body(edit)
                .exchange();
    }

    private static long currentVersion(RestTestClient customer) {
        return customer.get()
                .uri(CURRENT_CUSTOMER)
                .exchange()
                .expectStatus()
                .isOk()
                .returnResult(Versioned.class)
                .getResponseBody()
                .version();
    }

    /** The version of a Customer. */
    private record Versioned(long version) {}
}
