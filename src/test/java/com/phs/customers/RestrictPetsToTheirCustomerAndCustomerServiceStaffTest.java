package com.phs.customers;

import static com.phs.customers.CustomersApi.createCustomer;
import static com.phs.customers.PetsApi.addPetOfCustomer;
import static com.phs.customers.PetsApi.dog;
import static com.phs.customers.PetsApi.requestAddOwnPet;
import static com.phs.customers.PetsApi.requestAddPetOfCustomer;
import static com.phs.customers.PetsApi.requestEditPet;
import static com.phs.customers.PetsApi.requestMarkPet;
import static com.phs.customers.PetsApi.requestOwnPets;
import static com.phs.customers.PetsApi.requestPet;
import static com.phs.customers.PetsApi.requestPetsOfCustomer;

import com.phs.support.ApiTest;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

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
    void neither_veterinarians_nor_customers_list_the_pets_of_a_customer(String role) {
        // given
        var customerId = createCustomer(asNewStaffMember("CUSTOMER_SERVICE_STAFF"), "Vũ Thị Yến", uniquePhoneNumber());
        var reader = signedInAs(role);

        // when
        var response = requestPetsOfCustomer(reader, customerId);

        // then
        expectForbidden(response);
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
    void neither_veterinarians_nor_admins_edit_or_mark_a_pet(String role) {
        // given
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var customerId = createCustomer(customerServiceStaff, "Đinh Công Sơn", uniquePhoneNumber());
        var petId = addPetOfCustomer(customerServiceStaff, customerId, dog("Tiêu"));
        var other = signedInAs(role);

        // when
        var edited = requestEditPet(other, petId, Map.of("name", "Tiêu", "species", "DOG", "version", 0));
        var markedDeceased = requestMarkPet(other, petId, "mark-deceased");
        var markedNoLongerOwned = requestMarkPet(other, petId, "mark-no-longer-owned");

        // then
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
