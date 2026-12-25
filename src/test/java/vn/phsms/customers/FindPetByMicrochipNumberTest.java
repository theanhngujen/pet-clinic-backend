package vn.phsms.customers;

import static vn.phsms.customers.MicrochipsApi.correctMicrochipNumber;
import static vn.phsms.customers.MicrochipsApi.recordMicrochip;
import static vn.phsms.customers.MicrochipsApi.requestPetsWithMicrochip;
import static vn.phsms.customers.MicrochipsApi.uniqueMicrochipNumber;
import static vn.phsms.customers.PetsApi.requestMarkPet;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** Every test starts with a dog whose Microchip is on record. */
class FindPetByMicrochipNumberTest extends ApiTest {

    private final String number = uniqueMicrochipNumber();
    private RestTestClient customerServiceStaff;
    private UUID petId;

    @BeforeEach
    void addPetWithMicrochip() {
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        petId = addPetOfNewCustomer(customerServiceStaff);
        recordMicrochip(customerServiceStaff, petId, number);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN", "ADMIN"})
    void staff_of_any_clinic_and_admins_find_a_pet_by_the_number_the_scanner_shows(String role) {
        // given
        var notOfTheClinic = signedInAs(role);

        // when
        var response = requestPetsWithMicrochip(notOfTheClinic, number);

        // then
        expectRecords(response, petId)
                .jsonPath("$[0].name")
                .isEqualTo("Vàng")
                .jsonPath("$[0].status")
                .isEqualTo("ACTIVE")
                .jsonPath("$[0].microchip.number")
                .isEqualTo(number);
    }

    @ParameterizedTest
    @CsvSource({"mark-deceased, DECEASED", "mark-no-longer-owned, NO_LONGER_OWNED"})
    void pet_that_is_no_longer_active_is_still_found(String stateChange, String status) {
        // given
        requestMarkPet(customerServiceStaff, petId, stateChange).expectStatus().isOk();

        // when
        var response = requestPetsWithMicrochip(customerServiceStaff, number);

        // then
        expectRecords(response, petId).jsonPath("$[0].status").isEqualTo(status);
    }

    @Test
    void pet_that_changed_customers_is_found_with_its_earlier_records_active_one_first_then_latest_added() {
        // given
        requestMarkPet(customerServiceStaff, petId, "mark-no-longer-owned")
                .expectStatus()
                .isOk();
        clock.advance(Duration.ofMinutes(1));
        var ofSecondCustomer = addPetOfNewCustomer(customerServiceStaff);
        recordMicrochip(customerServiceStaff, ofSecondCustomer, number);
        requestMarkPet(customerServiceStaff, ofSecondCustomer, "mark-no-longer-owned")
                .expectStatus()
                .isOk();
        clock.advance(Duration.ofMinutes(-2));
        var ofThirdCustomer = addPetOfNewCustomer(asNewStaffMember("CUSTOMER_SERVICE_STAFF"));
        recordMicrochip(customerServiceStaff, ofThirdCustomer, number);

        // when
        var response = requestPetsWithMicrochip(customerServiceStaff, number);

        // then
        expectRecords(response, ofThirdCustomer, ofSecondCustomer, petId);
    }

    @Test
    void pet_is_found_by_its_correct_number_and_no_longer_by_the_earlier_one() {
        // given
        var correct = uniqueMicrochipNumber();
        correctMicrochipNumber(customerServiceStaff, petId, correct);

        // when
        var byCorrect = requestPetsWithMicrochip(customerServiceStaff, correct);
        var byEarlier = requestPetsWithMicrochip(customerServiceStaff, number);

        // then
        expectRecords(byCorrect, petId);
        expectRecords(byEarlier);
    }

    @Test
    void number_no_pet_carries_finds_no_pet() {
        // when
        var response = requestPetsWithMicrochip(customerServiceStaff, uniqueMicrochipNumber());

        // then
        expectRecords(response);
    }

    @Test
    void search_for_a_number_that_is_not_exactly_15_digits_is_refused() {
        // when
        var response = requestPetsWithMicrochip(customerServiceStaff, number.substring(1));

        // then
        expectRefused(response, 400, "invalid-microchip-number");
    }

    @Test
    void customer_cannot_search_pets_by_microchip_number() {
        // given
        var customer = signedInAs("CUSTOMER");

        // when
        var response = requestPetsWithMicrochip(customer, number);

        // then
        expectForbidden(response);
    }
}
