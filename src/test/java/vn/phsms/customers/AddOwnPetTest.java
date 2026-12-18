package vn.phsms.customers;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestAddOwnPet;
import static vn.phsms.customers.PetsApi.requestOwnPets;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.phsms.support.ApiTest;

class AddOwnPetTest extends ApiTest {

    @Test
    void customer_adds_a_dog_and_sees_it_among_their_pets() {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));

        // when
        var response = requestAddOwnPet(customer, dog("Mực"));

        // then
        var location = response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo("Mực")
                .jsonPath("$.species")
                .isEqualTo("DOG")
                .jsonPath("$.breed")
                .isEqualTo("Phú Quốc Ridgeback")
                .jsonPath("$.sex")
                .isEqualTo("MALE")
                .jsonPath("$.dateOfBirth")
                .isEqualTo("2023-04-15")
                .jsonPath("$.status")
                .isEqualTo("ACTIVE")
                .returnResult()
                .getResponseHeaders()
                .getLocation();
        assertThat(location).isNotNull();
        requestOwnPets(customer)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(1)
                .jsonPath("$[0].name")
                .isEqualTo("Mực")
                .jsonPath("$[0].species")
                .isEqualTo("DOG");
    }

    @Test
    void customer_adds_a_cat_known_only_by_its_name() {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));

        // when
        var response = requestAddOwnPet(customer, Map.of("name", "Mướp", "species", "CAT"));

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.species")
                .isEqualTo("CAT")
                .jsonPath("$.breed")
                .isEmpty()
                .jsonPath("$.sex")
                .isEmpty()
                .jsonPath("$.dateOfBirth")
                .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"RABBIT", "HAMSTER", "dog bird"})
    void pet_of_a_species_other_than_dog_or_cat_is_rejected_with_species_not_supported(String species) {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));

        // when
        var response = requestAddOwnPet(customer, Map.of("name", "Bông", "species", species));

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("species-not-supported");
        requestOwnPets(customer)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(0);
    }
}
