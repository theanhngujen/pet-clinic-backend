package vn.phsms.customers;

import static java.util.Collections.nCopies;
import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.MicrochipsApi.correctMicrochipNumber;
import static vn.phsms.customers.MicrochipsApi.recordMicrochip;
import static vn.phsms.customers.MicrochipsApi.requestCorrectMicrochipNumber;
import static vn.phsms.customers.MicrochipsApi.requestEarlierMicrochipNumbers;
import static vn.phsms.customers.MicrochipsApi.requestRecordMicrochip;
import static vn.phsms.customers.MicrochipsApi.uniqueMicrochipNumber;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestMarkPet;
import static vn.phsms.customers.PetsApi.requestPet;
import static vn.phsms.customers.PetsApi.versionOf;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;

/**
 * Every test starts at 09:01 in Vietnam on 1 June 2026, a minute after a mistyped number was recorded for the Microchip
 * that a Customer's dog has carried since 9 March 2024.
 */
class CorrectMicrochipNumberTest extends ApiTest {

    private static final String REASON = "Two digits were swapped";

    private final String mistyped = uniqueMicrochipNumber();
    private final String correct = uniqueMicrochipNumber();
    private RestTestClient customer;
    private RestTestClient customerServiceStaff;
    private UUID petId;

    @BeforeEach
    void recordMistypedNumber() {
        customer = signedInAs("CUSTOMER");
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        petId = addOwnPet(customer, dog("Vàng"));
        requestRecordMicrochip(customerServiceStaff, petId, Map.of("number", mistyped, "implantedOn", "2024-03-09"))
                .expectStatus()
                .isCreated();
        clock.advance(Duration.ofMinutes(1));
    }

    @ParameterizedTest
    @CsvSource({"CUSTOMER_SERVICE_STAFF, VETERINARIAN", "VETERINARIAN, CUSTOMER_SERVICE_STAFF", "VETERINARIAN, ADMIN"})
    void staff_of_any_clinic_correct_the_number_and_the_earlier_one_shows_who_did_it_when_and_why(
            String role, String readerRole) {
        // given
        var corrector = createStaffMember(role);
        var staffMember = signedIn(signIn(corrector.username(), corrector.password()));
        var version = versionOf(staffMember, petId);

        // when
        var response = requestCorrectMicrochipNumber(
                staffMember, petId, Map.of("number", correct, "reason", "  " + REASON + " ", "version", version));

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.microchip.number")
                .isEqualTo(correct)
                .jsonPath("$.microchip.implantedOn")
                .isEqualTo("2024-03-09")
                .jsonPath("$.version")
                .isEqualTo(version + 1);
        clock.advance(Duration.ofMinutes(1));
        requestEarlierMicrochipNumbers(signedInAs(readerRole), petId)
                .expectStatus()
                .isOk()
                .expectBody()
                .json("""
                        [{"number": "%s", "replacedBy": "%s", "replacedByUsername": "%s",
                          "replacedAt": "2026-06-01T02:01:00Z", "reason": "%s"}]
                        """.formatted(mistyped, corrector.id(), corrector.username(), REASON), JsonCompareMode.STRICT);
    }

    @Test
    void number_corrected_twice_keeps_both_earlier_ones_latest_replaced_first() {
        // given
        var mistypedAgain = uniqueMicrochipNumber();
        correctMicrochipNumber(customerServiceStaff, petId, mistypedAgain);
        clock.advance(Duration.ofMinutes(1));

        // when
        correctMicrochipNumber(customerServiceStaff, petId, correct);

        // then
        requestEarlierMicrochipNumbers(customerServiceStaff, petId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(2)
                .jsonPath("$[0].number")
                .isEqualTo(mistypedAgain)
                .jsonPath("$[1].number")
                .isEqualTo(mistyped);
    }

    @Test
    void earlier_number_is_free_for_another_pet() {
        // given
        correctMicrochipNumber(customerServiceStaff, petId, correct);
        var otherPetId = addPetOfNewCustomer(customerServiceStaff);

        // when
        var response = requestRecordMicrochip(customerServiceStaff, otherPetId, Map.of("number", mistyped));

        // then
        response.expectStatus().isCreated();
    }

    @Test
    void number_the_microchip_already_has_changes_nothing() {
        // given
        var version = versionOf(customerServiceStaff, petId);

        // when
        var response = requestCorrectTo(mistyped, version);

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.version").isEqualTo(version);
        expectNoEarlierNumber(petId);
    }

    @Test
    void number_is_not_corrected_without_a_reason() {
        // given
        var version = versionOf(customerServiceStaff, petId);

        // when
        var leftOut = requestCorrectMicrochipNumber(
                customerServiceStaff, petId, Map.of("number", correct, "version", version));
        var blank = requestCorrectMicrochipNumber(
                customerServiceStaff, petId, Map.of("number", correct, "reason", " ", "version", version));
        var tooLong = requestCorrectMicrochipNumber(
                customerServiceStaff, petId, Map.of("number", correct, "reason", "a".repeat(501), "version", version));

        // then
        for (var response : new ResponseSpec[] {leftOut, blank, tooLong}) {
            expectInvalid(response, "reason");
        }
        expectNotCorrected();
    }

    @Test
    void number_that_is_not_exactly_15_digits_is_no_correct_one() {
        // given
        var version = versionOf(customerServiceStaff, petId);

        // when
        var response = requestCorrectTo(correct + "0", version);

        // then
        expectRefused(response, 400, "invalid-microchip-number");
        expectNotCorrected();
    }

    @Test
    void number_another_active_pet_has_is_refused_as_the_correct_one() {
        // given
        recordMicrochip(customerServiceStaff, addPetOfNewCustomer(customerServiceStaff), correct);
        var version = versionOf(customerServiceStaff, petId);

        // when
        var response = requestCorrectTo(correct, version);

        // then
        expectRefused(response, 409, "duplicate-microchip");
        expectNotCorrected();
    }

    @Test
    void number_corrected_from_an_outdated_version_is_refused_with_concurrent_modification() {
        // given
        var readVersion = versionOf(customerServiceStaff, petId);
        correctMicrochipNumber(customerServiceStaff, petId, uniqueMicrochipNumber());

        // when
        var response = requestCorrectTo(correct, readVersion);

        // then
        expectRefused(response, 409, "concurrent-modification");
    }

    @Test
    void pet_without_a_microchip_has_no_number_to_correct() {
        // given
        var withoutMicrochip = addPetOfNewCustomer(customerServiceStaff);

        // when
        var response = requestCorrectMicrochipNumber(
                customerServiceStaff, withoutMicrochip, Map.of("number", correct, "reason", REASON, "version", 0));

        // then
        expectRefused(response, 409, "pet-has-no-microchip");
        expectNoEarlierNumber(withoutMicrochip);
    }

    @ParameterizedTest
    @ValueSource(strings = {"mark-deceased", "mark-no-longer-owned"})
    void number_of_a_pet_that_is_no_longer_active_is_not_corrected(String stateChange) {
        // given
        requestMarkPet(customerServiceStaff, petId, stateChange).expectStatus().isOk();
        var version = versionOf(customerServiceStaff, petId);

        // when
        var response = requestCorrectTo(correct, version);

        // then
        expectRefused(response, 409, "pet-not-active");
        expectNotCorrected();
    }

    @Test
    void unknown_pet_is_refused_with_pet_not_found() {
        // given
        var unknownId = UUID.randomUUID();

        // when
        var corrected = requestCorrectMicrochipNumber(
                customerServiceStaff, unknownId, Map.of("number", correct, "reason", REASON, "version", 0));
        var earlierNumbers = requestEarlierMicrochipNumbers(customerServiceStaff, unknownId);

        // then
        expectRefused(corrected, 404, "pet-not-found");
        expectRefused(earlierNumbers, 404, "pet-not-found");
    }

    @Test
    void neither_the_customer_of_the_pet_nor_an_admin_corrects_its_number() {
        // given
        Map<String, Object> request =
                Map.of("number", correct, "reason", REASON, "version", versionOf(customer, petId));

        // when
        var asCustomer = requestCorrectMicrochipNumber(customer, petId, request);
        var asAdmin = requestCorrectMicrochipNumber(asFirstAdmin(), petId, request);

        // then
        expectForbidden(asCustomer);
        expectForbidden(asAdmin);
        expectNotCorrected();
    }

    @Test
    void customer_does_not_read_the_earlier_numbers_of_their_pet() {
        // given
        correctMicrochipNumber(customerServiceStaff, petId, correct);

        // when
        var response = requestEarlierMicrochipNumbers(customer, petId);

        // then
        expectForbidden(response);
    }

    @RepeatedTest(value = 5, failureThreshold = 1)
    void only_one_of_several_numbers_given_as_the_correct_one_at_once_is_kept() throws Exception {
        // given
        var version = versionOf(customerServiceStaff, petId);
        Callable<String> correcting = () -> codeOf(requestCorrectTo(uniqueMicrochipNumber(), version));

        // when
        var answers = atOnce(nCopies(4, correcting));

        // then
        assertThat(answers)
                .containsExactlyInAnyOrder(
                        "accepted", "concurrent-modification", "concurrent-modification", "concurrent-modification");
        requestEarlierMicrochipNumbers(customerServiceStaff, petId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(1);
    }

    private ResponseSpec requestCorrectTo(String number, long version) {
        return requestCorrectMicrochipNumber(
                customerServiceStaff, petId, Map.of("number", number, "reason", REASON, "version", version));
    }

    private void expectNotCorrected() {
        requestPet(customerServiceStaff, petId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.microchip.number")
                .isEqualTo(mistyped);
        expectNoEarlierNumber(petId);
    }

    private void expectNoEarlierNumber(UUID id) {
        requestEarlierMicrochipNumbers(customerServiceStaff, id)
                .expectStatus()
                .isOk()
                .expectBody()
                .json("[]", JsonCompareMode.STRICT);
    }
}
