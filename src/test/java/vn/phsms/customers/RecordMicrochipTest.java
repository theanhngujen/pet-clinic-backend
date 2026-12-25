package vn.phsms.customers;

import static java.util.Collections.nCopies;
import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.MicrochipsApi.recordMicrochip;
import static vn.phsms.customers.MicrochipsApi.requestRecordMicrochip;
import static vn.phsms.customers.MicrochipsApi.uniqueMicrochipNumber;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestMarkPet;
import static vn.phsms.customers.PetsApi.requestPet;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** Every test starts at 09:00 in Vietnam on 1 June 2026 with a dog without a Microchip on record. */
class RecordMicrochipTest extends ApiTest {

    private final String number = uniqueMicrochipNumber();
    private RestTestClient customerServiceStaff;
    private UUID petId;

    @BeforeEach
    void addPet() {
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        petId = addPetOfNewCustomer(customerServiceStaff);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN"})
    void staff_of_any_clinic_record_the_microchip_a_pet_carries_with_its_implantation_date(String role) {
        // given
        var staffOfAnotherClinic = asNewStaffMember(role);

        // when
        var response = requestRecordMicrochip(
                staffOfAnotherClinic, petId, Map.of("number", number, "implantedOn", "2024-03-09"));

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.id")
                .isEqualTo(petId.toString())
                .jsonPath("$.microchip.number")
                .isEqualTo(number);
        requestPet(customerServiceStaff, petId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.microchip.number")
                .isEqualTo(number)
                .jsonPath("$.microchip.implantedOn")
                .isEqualTo("2024-03-09")
                .jsonPath("$.microchip.visitId")
                .isEmpty()
                .jsonPath("$.microchip.clinicId")
                .isEmpty()
                .jsonPath("$.microchip.clinicName")
                .isEmpty();
    }

    @Test
    void implantation_date_that_is_not_known_is_left_out() {
        // when
        var response = requestRecordMicrochip(customerServiceStaff, petId, Map.of("number", number));

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.microchip.number")
                .isEqualTo(number)
                .jsonPath("$.microchip.implantedOn")
                .isEmpty();
    }

    @Test
    void implantation_date_is_today_in_vietnam_or_earlier_but_not_in_the_future() {
        // given
        clock.set(Instant.parse("2026-06-01T18:00:00Z"));
        var signedInAgain = asNewStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var tomorrow =
                requestRecordMicrochip(signedInAgain, petId, Map.of("number", number, "implantedOn", "2026-06-03"));
        var today = requestRecordMicrochip(signedInAgain, petId, Map.of("number", number, "implantedOn", "2026-06-02"));

        // then
        expectRefused(tomorrow, 400, "implantation-date-in-future");
        today.expectStatus().isCreated();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "94100001234567",
                "9410000123456789",
                "94100001234567A",
                "941 000 012 345 678",
                " 941000012345678",
                "941000012345678\n",
                "٩٤١٠٠٠٠١٢٣٤٥٦٧٨"
            })
    void number_that_is_not_exactly_15_digits_is_refused(String notANumber) {
        // when
        var response = requestRecordMicrochip(customerServiceStaff, petId, Map.of("number", notANumber));

        // then
        expectRefused(response, 400, "invalid-microchip-number");
        expectNoMicrochip();
    }

    @Test
    void microchip_without_its_number_is_refused() {
        // when
        var response = requestRecordMicrochip(customerServiceStaff, petId, Map.of("implantedOn", "2024-03-09"));

        // then
        expectInvalid(response, "number");
        expectNoMicrochip();
    }

    @ParameterizedTest
    @ValueSource(strings = {"mark-deceased", "mark-no-longer-owned"})
    void pet_that_is_no_longer_active_gets_no_microchip(String stateChange) {
        // given
        requestMarkPet(customerServiceStaff, petId, stateChange).expectStatus().isOk();

        // when
        var response = requestRecordMicrochip(customerServiceStaff, petId, Map.of("number", number));

        // then
        expectRefused(response, 409, "pet-not-active");
        expectNoMicrochip();
    }

    @Test
    void pet_that_has_a_microchip_is_not_given_another_number_by_recording_it() {
        // given
        recordMicrochip(customerServiceStaff, petId, number);

        // when
        var response = requestRecordMicrochip(customerServiceStaff, petId, Map.of("number", uniqueMicrochipNumber()));

        // then
        expectRefused(response, 409, "pet-already-has-microchip");
        requestPet(customerServiceStaff, petId)
                .expectBody()
                .jsonPath("$.microchip.number")
                .isEqualTo(number);
    }

    @Test
    void microchip_of_an_unknown_pet_is_refused_with_pet_not_found() {
        // when
        var response = requestRecordMicrochip(customerServiceStaff, UUID.randomUUID(), Map.of("number", number));

        // then
        expectRefused(response, 404, "pet-not-found");
    }

    @Test
    void neither_the_customer_of_the_pet_nor_an_admin_records_its_microchip() {
        // given
        var customer = signedInAs("CUSTOMER");
        var ownPetId = addOwnPet(customer, dog("Mực"));

        // when
        var asCustomer = requestRecordMicrochip(customer, ownPetId, Map.of("number", number));
        var asAdmin = requestRecordMicrochip(asFirstAdmin(), ownPetId, Map.of("number", number));

        // then
        expectForbidden(asCustomer);
        expectForbidden(asAdmin);
    }

    @Test
    void number_another_active_pet_has_is_refused_with_duplicate_microchip() {
        // given
        recordMicrochip(customerServiceStaff, addPetOfNewCustomer(customerServiceStaff), number);

        // when
        var response = requestRecordMicrochip(customerServiceStaff, petId, Map.of("number", number));

        // then
        expectRefused(response, 409, "duplicate-microchip");
        expectNoMicrochip();
    }

    @ParameterizedTest
    @ValueSource(strings = {"mark-deceased", "mark-no-longer-owned"})
    void number_is_accepted_once_the_other_pet_is_no_longer_active(String stateChange) {
        // given
        var otherPetId = addPetOfNewCustomer(customerServiceStaff);
        recordMicrochip(customerServiceStaff, otherPetId, number);
        requestMarkPet(customerServiceStaff, otherPetId, stateChange)
                .expectStatus()
                .isOk();

        // when
        var response = requestRecordMicrochip(customerServiceStaff, petId, Map.of("number", number));

        // then
        response.expectStatus().isCreated();
        requestPet(customerServiceStaff, otherPetId)
                .expectBody()
                .jsonPath("$.microchip.number")
                .isEqualTo(number);
    }

    @RepeatedTest(value = 5, failureThreshold = 1)
    void number_recorded_for_several_pets_at_once_is_accepted_for_one_of_them() throws Exception {
        // given
        var requests = new ArrayList<Callable<String>>();
        for (var i = 0; i < 4; i++) {
            var id = addPetOfNewCustomer(customerServiceStaff);
            requests.add(() -> codeOf(requestRecordMicrochip(customerServiceStaff, id, Map.of("number", number))));
        }

        // when
        var answers = atOnce(requests);

        // then
        assertThat(answers)
                .containsExactlyInAnyOrder(
                        "accepted", "duplicate-microchip", "duplicate-microchip", "duplicate-microchip");
    }

    @RepeatedTest(value = 5, failureThreshold = 1)
    void microchip_recorded_several_times_at_once_is_accepted_once_and_never_called_a_duplicate() throws Exception {
        // given
        Callable<String> recording =
                () -> codeOf(requestRecordMicrochip(customerServiceStaff, petId, Map.of("number", number)));

        // when
        var answers = atOnce(nCopies(4, recording));

        // then
        assertThat(answers).containsOnlyOnce("accepted");
        assertThat(answers)
                .filteredOn(answer -> !answer.equals("accepted"))
                .isSubsetOf("pet-already-has-microchip", "concurrent-modification");
    }

    private void expectNoMicrochip() {
        requestPet(customerServiceStaff, petId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.microchip")
                .isEmpty();
    }
}
