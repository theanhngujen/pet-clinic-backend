package vn.phsms.customers;

import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.PetsApi.PETS_OF_CUSTOMER;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestAddPetOfCustomer;
import static vn.phsms.customers.PetsApi.requestEditPet;
import static vn.phsms.customers.PetsApi.requestOwnPets;
import static vn.phsms.customers.PetsApi.versionOf;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import vn.phsms.support.ApiTest;

class ManagePetsAtFrontDeskTest extends ApiTest {

    @Test
    void customer_service_staff_add_a_pet_to_a_customer_who_has_no_customer_account() {
        // given
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var customerId = createCustomer(customerServiceStaff, "Trần Thị Thu", uniquePhoneNumber());

        // when
        var response =
                requestAddPetOfCustomer(customerServiceStaff, customerId, Map.of("name", "Na", "species", "CAT"));

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.customerId")
                .isEqualTo(customerId.toString())
                .jsonPath("$.name")
                .isEqualTo("Na")
                .jsonPath("$.status")
                .isEqualTo("ACTIVE");
        customerServiceStaff
                .get()
                .uri(PETS_OF_CUSTOMER, customerId)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(1)
                .jsonPath("$[0].name")
                .isEqualTo("Na");
    }

    @Test
    void customer_sees_the_pets_added_at_the_front_desk_once_they_sign_in() {
        // given
        var phoneNumber = uniquePhoneNumber();
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var customerId = createCustomer(customerServiceStaff, "Phan Văn Hải", phoneNumber);
        var petId = addPetOfCustomer(customerServiceStaff, customerId, dog("Cún"));

        // when
        var customer = signedIn(signInCustomer(phoneNumber));

        // then
        requestOwnPets(customer)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(1)
                .jsonPath("$[0].id")
                .isEqualTo(petId.toString());
    }

    @Test
    void customer_service_staff_of_any_clinic_edit_a_pet_the_customer_added_in_the_app() {
        // given
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));
        var petId = addOwnPet(customer, dog("Bơ"));
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var response = requestEditPet(
                customerServiceStaff,
                petId,
                Map.of("name", "Bơ", "species", "DOG", "breed", "Poodle", "version", versionOf(customer, petId)));

        // then
        response.expectStatus().isOk();
        requestOwnPets(customer)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[0].breed")
                .isEqualTo("Poodle");
    }

    @Test
    void pet_of_an_unknown_customer_is_rejected_with_customer_not_found() {
        // given
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var response = requestAddPetOfCustomer(customerServiceStaff, UUID.randomUUID(), dog("Không chủ"));

        // then
        response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("customer-not-found");
    }
}
