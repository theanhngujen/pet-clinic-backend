package vn.phsms.customers;

import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.PetsApi.PETS_OF_CUSTOMER;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestAddOwnPet;
import static vn.phsms.customers.PetsApi.requestAddPetOfCustomer;
import static vn.phsms.customers.PetsApi.requestEditPet;
import static vn.phsms.customers.PetsApi.requestMarkPet;
import static vn.phsms.customers.PetsApi.requestOwnPets;
import static vn.phsms.customers.PetsApi.requestPet;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

class RestrictPetsToTheirCustomerAndCustomerServiceStaffTest extends ApiTest {

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "ADMIN", "CUSTOMER"})
    void only_customer_service_staff_add_and_list_the_pets_of_a_customer(String role) {
        // given
        var customerId = createCustomer(asNewStaffMember("CUSTOMER_SERVICE_STAFF"), "Vũ Thị Yến", uniquePhoneNumber());
        var notCustomerServiceStaff = signedInAs(role);

        // when
        var added = requestAddPetOfCustomer(notCustomerServiceStaff, customerId, dog("Lạc"));
        var listed =
                notCustomerServiceStaff.get().uri(PETS_OF_CUSTOMER, customerId).exchange();

        // then
        added.expectStatus().isForbidden().expectBody().jsonPath("$.code").isEqualTo("access-denied");
        listed.expectStatus().isForbidden().expectBody().jsonPath("$.code").isEqualTo("access-denied");
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "ADMIN", "CUSTOMER_SERVICE_STAFF"})
    void only_customers_add_and_list_their_own_pets(String role) {
        // given
        var notCustomer = signedInAs(role);

        // when
        var added = requestAddOwnPet(notCustomer, dog("Gấu"));
        var listed = requestOwnPets(notCustomer);

        // then
        added.expectStatus().isForbidden().expectBody().jsonPath("$.code").isEqualTo("access-denied");
        listed.expectStatus().isForbidden().expectBody().jsonPath("$.code").isEqualTo("access-denied");
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "ADMIN"})
    void neither_veterinarians_nor_admins_read_edit_or_mark_a_pet(String role) {
        // given
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var customerId = createCustomer(customerServiceStaff, "Đinh Công Sơn", uniquePhoneNumber());
        var petId = addPetOfCustomer(customerServiceStaff, customerId, dog("Tiêu"));
        var other = signedInAs(role);

        // when
        var read = requestPet(other, petId);
        var edited = requestEditPet(other, petId, Map.of("name", "Tiêu", "species", "DOG", "version", 0));
        var marked = requestMarkPet(other, petId, "mark-deceased");

        // then
        read.expectStatus().isForbidden();
        edited.expectStatus().isForbidden();
        marked.expectStatus().isForbidden();
        requestPet(customerServiceStaff, petId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.status")
                .isEqualTo("ACTIVE");
    }

    @Test
    void request_without_access_token_cannot_list_pets() {
        // given
        var anonymous = api;

        // when
        var response = requestOwnPets(anonymous);

        // then
        response.expectStatus().isUnauthorized();
    }

    private RestTestClient signedInAs(String role) {
        return switch (role) {
            case "ADMIN" -> asFirstAdmin();
            case "CUSTOMER" -> signedIn(signInCustomer(uniquePhoneNumber()));
            default -> asNewStaffMember(role);
        };
    }
}
