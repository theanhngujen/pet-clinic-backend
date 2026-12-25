package vn.phsms.customers;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.MicrochipsApi.correctMicrochipNumber;
import static vn.phsms.customers.MicrochipsApi.recordMicrochip;
import static vn.phsms.customers.MicrochipsApi.requestPetsWithMicrochip;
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
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** Every test starts with the dog of a Customer, whose Microchip Customer Service Staff recorded. */
@ExtendWith(OutputCaptureExtension.class)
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

    @Test
    void microchip_numbers_are_never_logged(CapturedOutput output) {
        // given
        var correct = uniqueMicrochipNumber();
        var otherPetId = addPetOfNewCustomer(customerServiceStaff);

        // when
        var duplicate = requestRecordMicrochip(customerServiceStaff, otherPetId, Map.of("number", number));
        var invalid = requestRecordMicrochip(customerServiceStaff, otherPetId, Map.of("number", number + "0"));
        var malformed =
                requestRecordMicrochip(customerServiceStaff, otherPetId, Map.of("number", Long.parseLong(number)));
        var invalidSearch = requestPetsWithMicrochip(customerServiceStaff, number + "0");
        correctMicrochipNumber(customerServiceStaff, petId, correct);
        recordMicrochip(customerServiceStaff, otherPetId, number);
        requestPetsWithMicrochip(customerServiceStaff, number).expectStatus().isOk();

        // then
        expectRefused(duplicate, 409, "duplicate-microchip");
        expectRefused(invalid, 400, "invalid-microchip-number");
        expectRefused(malformed, 400, "malformed-request");
        expectRefused(invalidSearch, 400, "invalid-microchip-number");
        assertThat(output.getAll())
                .contains("recorded the Microchip of Pet " + otherPetId)
                .contains("corrected the Microchip number of Pet " + petId)
                .doesNotContain(number)
                .doesNotContain(correct);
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
