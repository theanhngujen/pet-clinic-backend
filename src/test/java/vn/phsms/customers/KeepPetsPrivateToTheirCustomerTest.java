package vn.phsms.customers;

import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestEditPet;
import static vn.phsms.customers.PetsApi.requestOwnPets;
import static vn.phsms.customers.PetsApi.requestPet;
import static vn.phsms.customers.PetsApi.versionOf;

import java.util.Map;
import org.junit.jupiter.api.Test;
import vn.phsms.support.ApiTest;

class KeepPetsPrivateToTheirCustomerTest extends ApiTest {

    @Test
    void customer_cannot_see_the_pet_of_another_customer() {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Đốm"));
        var anotherCustomer = signedIn(signInCustomer(uniquePhoneNumber()));

        // when
        var response = requestPet(anotherCustomer, petId);

        // then
        response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("pet-not-found");
        requestOwnPets(anotherCustomer)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(0);
    }

    @Test
    void customer_cannot_edit_the_pet_of_another_customer() {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Mít"));
        var anotherCustomer = signedIn(signInCustomer(uniquePhoneNumber()));

        // when
        var response = requestEditPet(
                anotherCustomer,
                petId,
                Map.of("name", "Taken", "species", "DOG", "version", versionOf(customer, petId)));

        // then
        response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("pet-not-found");
        requestPet(customer, petId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo("Mít");
    }
}
