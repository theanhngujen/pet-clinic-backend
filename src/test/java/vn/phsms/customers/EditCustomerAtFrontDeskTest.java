package vn.phsms.customers;

import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.CustomersApi.requestCustomer;
import static vn.phsms.customers.CustomersApi.requestEditCustomer;
import static vn.phsms.customers.CustomersApi.versionOfCustomer;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** Every test starts with a Customer whose name was misspelled at the front desk. */
class EditCustomerAtFrontDeskTest extends ApiTest {

    private final String phoneNumber = uniquePhoneNumber();
    private RestTestClient customerServiceStaff;
    private UUID customerId;

    @BeforeEach
    void createMisspelledCustomer() {
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        customerId = createCustomer(customerServiceStaff, "Bùi Văn Hug", phoneNumber);
    }

    @Test
    void customer_service_staff_of_any_clinic_edit_the_name_and_contact_details_and_the_phone_number_stays() {
        // given
        var staffOfAnotherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var edit = Map.<String, Object>of(
                "name", "Bùi Văn Hùng",
                "email", "hung@example.com",
                "address", "5 Trần Phú, Huế",
                "version", versionOfCustomer(staffOfAnotherClinic, customerId));

        // when
        var response = requestEditCustomer(staffOfAnotherClinic, customerId, edit);

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.name").isEqualTo("Bùi Văn Hùng");
        requestCustomer(customerServiceStaff, customerId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo("Bùi Văn Hùng")
                .jsonPath("$.email")
                .isEqualTo("hung@example.com")
                .jsonPath("$.address")
                .isEqualTo("5 Trần Phú, Huế")
                .jsonPath("$.phoneNumber")
                .isEqualTo(phoneNumber);
    }

    @Test
    void edit_based_on_a_version_the_customer_has_changed_since_is_refused_with_concurrent_modification() {
        // given
        var readVersion = versionOfCustomer(customerServiceStaff, customerId);
        requestEditCustomer(customerServiceStaff, customerId, Map.of("name", "Bùi Hùng", "version", readVersion))
                .expectStatus()
                .isOk();

        // when
        var response = requestEditCustomer(
                customerServiceStaff, customerId, Map.of("name", "Bùi Văn Hùng", "version", readVersion));

        // then
        expectRefused(response, 409, "concurrent-modification");
    }

    @Test
    void edit_of_an_unknown_customer_answers_customer_not_found() {
        // given
        var unknownId = UUID.randomUUID();

        // when
        var response =
                requestEditCustomer(customerServiceStaff, unknownId, Map.of("name", "Bùi Văn Hùng", "version", 0));

        // then
        expectRefused(response, 404, "customer-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "VETERINARIAN", "CUSTOMER"})
    void only_customer_service_staff_edit_a_customer(String role) {
        // given
        var notCustomerServiceStaff = signedInAs(role);

        // when
        var response =
                requestEditCustomer(notCustomerServiceStaff, customerId, Map.of("name", "Bùi Văn Hùng", "version", 0));

        // then
        expectForbidden(response);
    }
}
