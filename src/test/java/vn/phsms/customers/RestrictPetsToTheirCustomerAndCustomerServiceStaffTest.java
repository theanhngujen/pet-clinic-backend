package vn.phsms.customers;

import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestAddOwnPet;
import static vn.phsms.customers.PetsApi.requestAddPetOfCustomer;
import static vn.phsms.customers.PetsApi.requestEditPet;
import static vn.phsms.customers.PetsApi.requestMarkPet;
import static vn.phsms.customers.PetsApi.requestOwnPets;
import static vn.phsms.customers.PetsApi.requestPet;
import static vn.phsms.customers.PetsApi.requestPetsOfCustomer;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.phsms.support.ApiTest;

class RestrictPetsToTheirCustomerAndCustomerServiceStaffTest extends ApiTest {

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "ADMIN", "CUSTOMER"})
    void only_customer_service_staff_add_a_pet_to_a_customer(String role) {
        // given
        var customerId = createCustomer(asNewStaffMember("CUSTOMER_SERVICE_STAFF"), "Vũ Thị Yến", uniquePhoneNumber());
        var notCustomerServiceStaff = signedInAs(role);

        // when
        var response = requestAddPetOfCustomer(notCustomerServiceStaff, customerId, dog("Lạc"));

        // then
        expectForbidden(response);
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER"})
    void neither_veterinarians_nor_customers_list_the_pets_of_a_customer_as_staff_do(String role) {
        // given
        var customerId = createCustomer(asNewStaffMember("CUSTOMER_SERVICE_STAFF"), "Vũ Thị Yến", uniquePhoneNumber());
        var reader = signedInAs(role);

        // when
        var response = requestPetsOfCustomer(reader, customerId);

        // then
        expectForbidden(response);
    }

    @Test
    void admin_lists_the_pets_of_the_customers_of_every_clinic_as_customer_service_staff_do() {
        // given
        var staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var staffOfAnotherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var customerId = createCustomer(staffMember, "Vũ Thị Yến", uniquePhoneNumber());
        var otherCustomerId = createCustomer(staffOfAnotherClinic, "Đinh Công Sơn", uniquePhoneNumber());
        addPetOfCustomer(staffMember, customerId, dog("Lạc"));
        addPetOfCustomer(staffOfAnotherClinic, otherCustomerId, dog("Tiêu"));

        // when
        var pets = requestPetsOfCustomer(asFirstAdmin(), customerId);
        var otherPets = requestPetsOfCustomer(asFirstAdmin(), otherCustomerId);

        // then
        expectSameRecords(pets, requestPetsOfCustomer(staffMember, customerId));
        expectSameRecords(otherPets, requestPetsOfCustomer(staffOfAnotherClinic, otherCustomerId));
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
    void veterinarians_and_admins_read_the_pet_of_any_customer_but_change_nothing(String role) {
        // given
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var customerId = createCustomer(customerServiceStaff, "Đinh Công Sơn", uniquePhoneNumber());
        var petId = addPetOfCustomer(customerServiceStaff, customerId, dog("Tiêu"));
        var other = signedInAs(role);

        // when
        var read = requestPet(other, petId);
        var readFromTheApp = requestPet(other, addOwnPet(signedInAs("CUSTOMER"), dog("Gấu")));
        var edited = requestEditPet(other, petId, Map.of("name", "Tiêu", "species", "DOG", "version", 0));
        var markedDeceased = requestMarkPet(other, petId, "mark-deceased");
        var markedNoLongerOwned = requestMarkPet(other, petId, "mark-no-longer-owned");

        // then
        expectSameRecords(read, requestPet(customerServiceStaff, petId));
        readFromTheApp
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.species")
                .isEqualTo("DOG")
                .jsonPath("$.breed")
                .isEqualTo("Phú Quốc Ridgeback")
                .jsonPath("$.sex")
                .isEqualTo("MALE")
                .jsonPath("$.dateOfBirth")
                .isEqualTo("2023-04-15");
        expectForbidden(edited);
        expectForbidden(markedDeceased);
        expectForbidden(markedNoLongerOwned);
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
}
