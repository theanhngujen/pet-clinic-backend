package vn.phsms.customers;

import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.PetsApi.PETS_OF_CUSTOMER;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestMarkPet;
import static vn.phsms.customers.PetsApi.requestOwnPets;
import static vn.phsms.customers.PetsApi.requestPet;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import vn.phsms.support.ApiTest;

class MarkPetNoLongerActiveTest extends ApiTest {

    @ParameterizedTest
    @CsvSource({"mark-deceased, DECEASED", "mark-no-longer-owned, NO_LONGER_OWNED"})
    void pet_the_customer_marks_leaves_their_active_pets_but_stays_on_record(String stateChange, String status) {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var markedPetId = addOwnPet(customer, dog("Tô"));
        var activePetId = addOwnPet(customer, dog("Bát"));

        // when
        var response = requestMarkPet(customer, markedPetId, stateChange);

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.status").isEqualTo(status);
        requestOwnPets(customer)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(1)
                .jsonPath("$[0].id")
                .isEqualTo(activePetId.toString());
        requestPet(customer, markedPetId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.status")
                .isEqualTo(status);
    }

    @ParameterizedTest
    @CsvSource({"mark-deceased, DECEASED", "mark-no-longer-owned, NO_LONGER_OWNED"})
    void pet_customer_service_staff_mark_leaves_the_active_pets_of_its_customer(String stateChange, String status) {
        // given
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var customerId = createCustomer(customerServiceStaff, "Lâm Văn Phúc", uniquePhoneNumber());
        var petId = addPetOfCustomer(customerServiceStaff, customerId, dog("Rex"));

        // when
        var response = requestMarkPet(customerServiceStaff, petId, stateChange);

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.status").isEqualTo(status);
        customerServiceStaff
                .get()
                .uri(PETS_OF_CUSTOMER, customerId)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(0);
    }

    @ParameterizedTest
    @CsvSource({"mark-deceased", "mark-no-longer-owned"})
    void customer_cannot_mark_the_pet_of_another_customer(String stateChange) {
        // given
        var owner = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(owner, dog("Sen"));
        var anotherCustomer = signedIn(signInCustomer(uniquePhoneNumber()));

        // when
        var response = requestMarkPet(anotherCustomer, petId, stateChange);

        // then
        response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("pet-not-found");
        requestPet(owner, petId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.status")
                .isEqualTo("ACTIVE");
    }
}
