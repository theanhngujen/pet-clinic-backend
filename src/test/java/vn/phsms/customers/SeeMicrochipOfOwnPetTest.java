package vn.phsms.customers;

import static vn.phsms.customers.MicrochipsApi.requestRecordMicrochip;
import static vn.phsms.customers.MicrochipsApi.uniqueMicrochipNumber;
import static vn.phsms.customers.PetPhotosApi.givePhoto;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestEditPet;
import static vn.phsms.customers.PetsApi.requestOwnPets;
import static vn.phsms.customers.PetsApi.requestPet;
import static vn.phsms.customers.PetsApi.versionOf;
import static vn.phsms.support.StoredPhotos.photoOf;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** Every test starts with the dog of a Customer, whose Microchip Customer Service Staff recorded. */
class SeeMicrochipOfOwnPetTest extends ApiTest {

    private final String number = uniqueMicrochipNumber();
    private RestTestClient customerServiceStaff;
    private RestTestClient customer;
    private UUID petId;

    @BeforeEach
    void recordMicrochipOfOwnPet() {
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        customer = signedInAs("CUSTOMER");
        petId = addOwnPet(customer, dog("Vàng"));
        requestRecordMicrochip(customerServiceStaff, petId, Map.of("number", number, "implantedOn", "2024-03-09"))
                .expectStatus()
                .isCreated();
    }

    @Test
    void customer_sees_the_microchip_number_of_their_pet() {
        // when
        var pets = requestOwnPets(customer);
        var pet = requestPet(customer, petId);

        // then
        expectRecords(pets, petId).jsonPath("$[0].microchip.number").isEqualTo(number);
        pet.expectStatus().isOk().expectBody().jsonPath("$.microchip.number").isEqualTo(number);
    }

    @Test
    void customer_cannot_change_the_microchip_by_editing_their_pet() {
        // given
        Map<String, Object> edit = Map.of(
                "name",
                "Vàng",
                "species",
                "DOG",
                "microchip",
                Map.of("number", uniqueMicrochipNumber()),
                "version",
                versionOf(customer, petId));

        // when
        var response = requestEditPet(customer, petId, edit);

        // then
        expectRefused(response, 400, "malformed-request");
        expectMicrochipUnchanged();
    }

    @Test
    void editing_the_pet_leaves_its_microchip_as_it_is() {
        // when
        for (var editor : new RestTestClient[] {customer, customerServiceStaff}) {
            requestEditPet(
                            editor,
                            petId,
                            Map.of("name", "Vàng Anh", "species", "CAT", "version", versionOf(editor, petId)))
                    .expectStatus()
                    .isOk();
        }

        // then
        expectMicrochipUnchanged();
    }

    @Test
    void another_photo_of_the_pet_leaves_its_microchip_as_it_is() throws Exception {
        // when
        givePhoto(customer, petId, photoOf("Vàng"));

        // then
        expectMicrochipUnchanged();
    }

    private void expectMicrochipUnchanged() {
        requestPet(customer, petId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.microchip.number")
                .isEqualTo(number)
                .jsonPath("$.microchip.implantedOn")
                .isEqualTo("2024-03-09");
    }
}
