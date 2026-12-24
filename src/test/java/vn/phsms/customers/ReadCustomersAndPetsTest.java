package vn.phsms.customers;

import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.CustomersApi.requestCustomer;
import static vn.phsms.customers.CustomersApi.requestFindCustomers;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestPet;
import static vn.phsms.customers.PetsApi.requestPetsOfCustomer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.phsms.support.ApiTest;

/** What Admins, and for one Pet also Veterinarians, read of the Customers they do not serve. */
class ReadCustomersAndPetsTest extends ApiTest {

    @Test
    void admin_finds_and_reads_customers_created_at_any_clinic_as_customer_service_staff_do() {
        // given
        var staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var staffOfAnotherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var phoneNumber = uniquePhoneNumber();
        var otherPhoneNumber = uniquePhoneNumber();
        var customerId = createCustomer(staffMember, "Mai Anh Thư", phoneNumber);
        var otherCustomerId = createCustomer(staffOfAnotherClinic, "Trịnh Văn Long", otherPhoneNumber);

        // when
        var found = requestFindCustomers(asFirstAdmin(), phoneNumber);
        var otherFound = requestFindCustomers(asFirstAdmin(), otherPhoneNumber);
        var read = requestCustomer(asFirstAdmin(), customerId);
        var otherRead = requestCustomer(asFirstAdmin(), otherCustomerId);

        // then
        expectSameRecords(found, requestFindCustomers(staffMember, phoneNumber));
        expectSameRecords(otherFound, requestFindCustomers(staffOfAnotherClinic, otherPhoneNumber));
        expectSameRecords(read, requestCustomer(staffMember, customerId));
        expectSameRecords(otherRead, requestCustomer(staffOfAnotherClinic, otherCustomerId));
    }

    @Test
    void admin_lists_the_pets_of_customers_created_at_any_clinic_as_customer_service_staff_do() {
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
    @ValueSource(strings = {"VETERINARIAN", "ADMIN"})
    void veterinarians_and_admins_read_the_pet_of_any_customer(String role) {
        // given
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var petId = addPetOfNewCustomer(customerServiceStaff);
        var petAddedInTheApp = addOwnPet(signedInAs("CUSTOMER"), dog("Gấu"));
        var reader = signedInAs(role);

        // when
        var response = requestPet(reader, petId);
        var addedInTheApp = requestPet(reader, petAddedInTheApp);

        // then
        expectSameRecords(response, requestPet(customerServiceStaff, petId));
        addedInTheApp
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
    }
}
