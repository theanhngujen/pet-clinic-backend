package vn.phsms.customers;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/** Requests to the Customer endpoints that several tests share, also those of modules that build on Customers. */
public final class CustomersApi {

    static final String CUSTOMERS = "/api/v1/customers";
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

    /** The national form of a Vietnamese number given in E.164 form: +84901234567 becomes 0901234567. */
    static String nationalForm(String e164PhoneNumber) {
        return "0" + e164PhoneNumber.substring("+84".length());
    }

    /** The id of a Customer. */
    private record Identified(UUID id) {}
}
