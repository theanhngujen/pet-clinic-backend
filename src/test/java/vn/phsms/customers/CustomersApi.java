package vn.phsms.customers;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/** Requests to the Customer endpoints that several tests share, also those of modules that build on Customers. */
public final class CustomersApi {

    public static final String CUSTOMERS = "/api/v1/customers";
    static final String CUSTOMER = CUSTOMERS + "/{id}";
    public static final String CURRENT_CUSTOMER = CUSTOMERS + "/me";

    private CustomersApi() {}

    static ResponseSpec requestCreateCustomer(RestTestClient client, String name, String phoneNumber) {
        return client.post()
                .uri(CUSTOMERS)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", name, "phoneNumber", phoneNumber))
                .exchange();
    }

    /** Creates a Customer and returns their id, failing the test if it is refused. */
    public static UUID createCustomer(RestTestClient client, String name, String phoneNumber) {
        return requestCreateCustomer(client, name, phoneNumber)
                .expectStatus()
                .isCreated()
                .returnResult(Identified.class)
                .getResponseBody()
                .id();
    }

    /** The id of the signed-in Customer, failing the test if they cannot read it. */
    public static UUID currentCustomerId(RestTestClient customer) {
        return customer.get()
                .uri(CURRENT_CUSTOMER)
                .exchange()
                .expectStatus()
                .isOk()
                .returnResult(Identified.class)
                .getResponseBody()
                .id();
    }

    static ResponseSpec requestFindCustomers(RestTestClient client, String phoneNumber) {
        return client.get()
                .uri(uri -> uri.path(CUSTOMERS)
                        .queryParam("phoneNumber", phoneNumber)
                        .build())
                .exchange();
    }

    static ResponseSpec requestCustomer(RestTestClient client, UUID customerId) {
        return client.get().uri(CUSTOMER, customerId).exchange();
    }

    static ResponseSpec requestEditCustomer(RestTestClient client, UUID customerId, Map<String, Object> edit) {
        return client.put()
                .uri(CUSTOMER, customerId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(edit)
                .exchange();
    }

    /** Gives the Customer this name and address and no email, failing the test if it is refused. */
    public static void editCustomer(RestTestClient customerServiceStaff, UUID customerId, String name, String address) {
        var version = versionOfCustomer(customerServiceStaff, customerId);
        requestEditCustomer(
                        customerServiceStaff, customerId, Map.of("name", name, "address", address, "version", version))
                .expectStatus()
                .isOk();
    }

    static ResponseSpec requestChangePhoneNumber(
            RestTestClient client, UUID customerId, String phoneNumber, long version) {
        return client.post()
                .uri(CUSTOMER + "/change-phone-number", customerId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("phoneNumber", phoneNumber, "version", version))
                .exchange();
    }

    /** Gives the Customer this phone number as Customer Service Staff, failing the test if it is refused. */
    public static void changePhoneNumber(RestTestClient customerServiceStaff, UUID customerId, String phoneNumber) {
        var version = versionOfCustomer(customerServiceStaff, customerId);
        requestChangePhoneNumber(customerServiceStaff, customerId, phoneNumber, version)
                .expectStatus()
                .isOk();
    }

    /** The version of the Customer as staff read it, failing the test if they cannot. */
    static long versionOfCustomer(RestTestClient staffMember, UUID customerId) {
        return requestCustomer(staffMember, customerId)
                .expectStatus()
                .isOk()
                .returnResult(Versioned.class)
                .getResponseBody()
                .version();
    }

    /** The national form of a Vietnamese number given in E.164 form: +84901234567 becomes 0901234567. */
    static String nationalForm(String e164PhoneNumber) {
        return "0" + e164PhoneNumber.substring("+84".length());
    }

    /** The id of a Customer. */
    private record Identified(UUID id) {}

    /** The version of a Customer. */
    private record Versioned(long version) {}
}
