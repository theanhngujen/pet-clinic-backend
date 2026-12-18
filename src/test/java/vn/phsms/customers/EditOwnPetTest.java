package vn.phsms.customers;

import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestEditPet;
import static vn.phsms.customers.PetsApi.requestPet;
import static vn.phsms.customers.PetsApi.versionOf;

import java.util.Map;
import org.junit.jupiter.api.Test;
import vn.phsms.support.ApiTest;

class EditOwnPetTest extends ApiTest {

    @Test
    void customer_edits_their_pet_and_sees_the_new_details() {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Vàng"));

        // when
        var response = requestEditPet(
                customer,
                petId,
                Map.of(
                        "name", "Vàng Anh",
                        "species", "CAT",
                        "breed", "Mèo mướp",
                        "sex", "FEMALE",
                        "dateOfBirth", "2024-01-20",
                        "version", versionOf(customer, petId)));

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.name").isEqualTo("Vàng Anh");
        requestPet(customer, petId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo("Vàng Anh")
                .jsonPath("$.species")
                .isEqualTo("CAT")
                .jsonPath("$.breed")
                .isEqualTo("Mèo mướp")
                .jsonPath("$.sex")
                .isEqualTo("FEMALE")
                .jsonPath("$.dateOfBirth")
                .isEqualTo("2024-01-20");
    }

    @Test
    void details_left_out_of_an_edit_are_cleared() {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Lu"));

        // when
        var response = requestEditPet(
                customer, petId, Map.of("name", "Lu", "species", "DOG", "version", versionOf(customer, petId)));

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.breed")
                .isEmpty()
                .jsonPath("$.sex")
                .isEmpty()
                .jsonPath("$.dateOfBirth")
                .isEmpty();
    }

    @Test
    void edit_to_a_species_other_than_dog_or_cat_is_rejected_with_species_not_supported() {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Ki"));

        // when
        var response = requestEditPet(
                customer, petId, Map.of("name", "Ki", "species", "PARROT", "version", versionOf(customer, petId)));

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("species-not-supported");
        requestPet(customer, petId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.species")
                .isEqualTo("DOG");
    }

    @Test
    void edit_based_on_an_outdated_version_is_refused_with_concurrent_modification() {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Bim"));
        var readVersion = versionOf(customer, petId);
        requestEditPet(customer, petId, Map.of("name", "Bim Bim", "species", "DOG", "version", readVersion))
                .expectStatus()
                .isOk();

        // when
        var response =
                requestEditPet(customer, petId, Map.of("name", "Bim Bon", "species", "DOG", "version", readVersion));

        // then
        response.expectStatus().isEqualTo(409).expectBody().jsonPath("$.code").isEqualTo("concurrent-modification");
    }
}
