package vn.phsms.customers;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/** Requests to the Pet endpoints that several tests share, also those of modules that build on Pets. */
public final class PetsApi {

    public static final String OWN_PETS = "/api/v1/customers/me/pets";
    static final String PETS_OF_CUSTOMER = "/api/v1/customers/{customerId}/pets";
    static final String PET = "/api/v1/pets/{id}";

    private PetsApi() {}

    /** A Pet as a Customer adds it in the app: a dog with every detail given. */
    public static Map<String, Object> dog(String name) {
        return Map.of(
                "name", name,
                "species", "DOG",
                "breed", "Phú Quốc Ridgeback",
                "sex", "MALE",
                "dateOfBirth", "2023-04-15");
    }

    public static ResponseSpec requestAddOwnPet(RestTestClient customer, Map<String, Object> pet) {
        return customer.post()
                .uri(OWN_PETS)
                .contentType(MediaType.APPLICATION_JSON)
                .body(pet)
                .exchange();
    }

    /** Adds a Pet as the signed-in Customer and returns its id, failing the test if it is refused. */
    public static UUID addOwnPet(RestTestClient customer, Map<String, Object> pet) {
        return idOf(requestAddOwnPet(customer, pet));
    }

    public static ResponseSpec requestAddPetOfCustomer(
            RestTestClient customerServiceStaff, UUID customerId, Map<String, Object> pet) {
        return customerServiceStaff
                .post()
                .uri(PETS_OF_CUSTOMER, customerId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(pet)
                .exchange();
    }

    /** Adds a Pet to a Customer as Customer Service Staff and returns its id, failing the test if it is refused. */
    public static UUID addPetOfCustomer(RestTestClient customerServiceStaff, UUID customerId, Map<String, Object> pet) {
        return idOf(requestAddPetOfCustomer(customerServiceStaff, customerId, pet));
    }

    static ResponseSpec requestPetsOfCustomer(RestTestClient client, UUID customerId) {
        return client.get().uri(PETS_OF_CUSTOMER, customerId).exchange();
    }

    static ResponseSpec requestOwnPets(RestTestClient customer) {
        return customer.get().uri(OWN_PETS).exchange();
    }

    public static ResponseSpec requestPet(RestTestClient client, UUID petId) {
        return client.get().uri(PET, petId).exchange();
    }

    public static ResponseSpec requestEditPet(RestTestClient client, UUID petId, Map<String, Object> edit) {
        return client.put()
                .uri(PET, petId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(edit)
                .exchange();
    }

    /** Sends a state change such as {@code mark-deceased} for the Pet and returns its response, whatever it is. */
    public static ResponseSpec requestMarkPet(RestTestClient client, UUID petId, String stateChange) {
        return client.post().uri(PET + "/" + stateChange, petId).exchange();
    }

    /** The version of the Pet as the client reads it, failing the test if it cannot. */
    public static long versionOf(RestTestClient client, UUID petId) {
        return requestPet(client, petId)
                .expectStatus()
                .isOk()
                .returnResult(Versioned.class)
                .getResponseBody()
                .version();
    }

    private static UUID idOf(ResponseSpec created) {
        return created.expectStatus()
                .isCreated()
                .returnResult(Versioned.class)
                .getResponseBody()
                .id();
    }

    /** The id and version of a Pet. */
    private record Versioned(UUID id, long version) {}
}
