package vn.phsms.visits;

import static java.util.Collections.nCopies;
import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.MicrochipsApi.correctMicrochipNumber;
import static vn.phsms.customers.MicrochipsApi.recordMicrochip;
import static vn.phsms.customers.MicrochipsApi.requestEarlierMicrochipNumbers;
import static vn.phsms.customers.MicrochipsApi.uniqueMicrochipNumber;
import static vn.phsms.visits.VisitsApi.implantMicrochip;
import static vn.phsms.visits.VisitsApi.requestImplantMicrochip;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

class ReplaceMicrochipByImplantTest extends WithVisitForImplant {

    private static final String REASON = "The scanner no longer reads it";

    private final String earlier = uniqueMicrochipNumber();

    @Test
    void implant_replaces_the_microchip_of_the_pet_and_the_earlier_number_shows_who_did_it_when_and_why() {
        // given
        recordMicrochip(customerServiceStaff, petId, earlier);

        // when
        var response = requestImplantMicrochip(
                veterinarian, visitId, Map.of("number", number, "replacementReason", "  " + REASON + " "));

        // then
        response.expectStatus().isCreated();
        pet().jsonPath("$.microchip.number")
                .isEqualTo(number)
                .jsonPath("$.microchip.implantedOn")
                .isEqualTo("2026-06-01")
                .jsonPath("$.microchip.visitId")
                .isEqualTo(visitId.toString());
        requestEarlierMicrochipNumbers(customerServiceStaff, petId)
                .expectStatus()
                .isOk()
                .expectBody()
                .json("""
                        [{"number": "%s", "replacedBy": "%s", "replacedByUsername": "%s",
                          "replacedAt": "2026-06-01T02:01:00Z", "reason": "%s"}]
                        """.formatted(earlier, assigned.id(), assigned.username(), REASON), JsonCompareMode.STRICT);
    }

    @Test
    void implant_that_replaces_a_microchip_is_refused_without_a_reason() {
        // given
        recordMicrochip(customerServiceStaff, petId, earlier);

        // when
        var leftOut = requestImplantMicrochip(veterinarian, visitId, Map.of("number", number));
        var blank = requestImplantMicrochip(veterinarian, visitId, Map.of("number", number, "replacementReason", " "));
        var tooLong = requestImplantMicrochip(
                veterinarian, visitId, Map.of("number", number, "replacementReason", "a".repeat(501)));

        // then
        for (var response : new ResponseSpec[] {leftOut, blank}) {
            expectRefused(response, 409, "replacement-reason-required");
        }
        expectInvalid(tooLong, "replacementReason");
        expectNotReplaced();
    }

    @Test
    void number_the_pet_has_already_is_not_implanted_again_even_with_a_reason() {
        // given
        recordMicrochip(customerServiceStaff, petId, earlier);

        // when
        var withoutReason = requestImplantMicrochip(veterinarian, visitId, Map.of("number", earlier));
        var withReason =
                requestImplantMicrochip(veterinarian, visitId, Map.of("number", earlier, "replacementReason", REASON));

        // then
        expectRefused(withoutReason, 409, "pet-already-has-microchip");
        expectRefused(withReason, 409, "pet-already-has-microchip");
        expectNotReplaced();
    }

    @RepeatedTest(value = 5, failureThreshold = 1)
    void implant_sent_several_times_at_once_is_recorded_and_charged_once() throws Exception {
        // given
        Callable<String> implanting =
                () -> codeOf(requestImplantMicrochip(veterinarian, visitId, Map.of("number", number)));

        // when
        var answers = atOnce(nCopies(4, implanting));

        // then
        assertThat(answers)
                .containsExactlyInAnyOrder(
                        "accepted",
                        "pet-already-has-microchip",
                        "pet-already-has-microchip",
                        "pet-already-has-microchip");
        servicesPerformed().expectBody().jsonPath("$.length()").isEqualTo(1);
    }

    @Test
    void number_of_an_implant_is_corrected_without_changing_where_and_when_it_was_implanted() {
        // given
        implantMicrochip(veterinarian, visitId, number);
        clock.advance(Duration.ofDays(1));
        var signedInAgain = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var correct = uniqueMicrochipNumber();

        // when
        correctMicrochipNumber(signedInAgain, petId, correct);

        // then
        customerServiceStaff = signedInAgain;
        pet().jsonPath("$.microchip.number")
                .isEqualTo(correct)
                .jsonPath("$.microchip.implantedOn")
                .isEqualTo("2026-06-01")
                .jsonPath("$.microchip.visitId")
                .isEqualTo(visitId.toString())
                .jsonPath("$.microchip.clinicName")
                .isEqualTo(clinicName);
    }

    @Test
    void implant_at_a_later_visit_of_another_clinic_replaces_an_implant() {
        // given
        implantMicrochip(veterinarian, visitId, earlier);
        clock.advance(Duration.ofDays(1));
        var otherVeterinarian = createStaffMember("VETERINARIAN");
        var staffOfOtherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF", otherVeterinarian.clinicId());
        var laterVisitId = startVisit(staffOfOtherClinic, otherVeterinarian.clinicId(), petId, otherVeterinarian.id());

        // when
        var response = requestImplantMicrochip(
                signedIn(signIn(otherVeterinarian.username(), otherVeterinarian.password())),
                laterVisitId,
                Map.of("number", number, "replacementReason", REASON));

        // then
        response.expectStatus().isCreated();
        customerServiceStaff = staffOfOtherClinic;
        pet().jsonPath("$.microchip.number")
                .isEqualTo(number)
                .jsonPath("$.microchip.implantedOn")
                .isEqualTo("2026-06-02")
                .jsonPath("$.microchip.visitId")
                .isEqualTo(laterVisitId.toString())
                .jsonPath("$.microchip.clinicId")
                .isEqualTo(otherVeterinarian.clinicId().toString());
    }

    private void expectNotReplaced() {
        pet().jsonPath("$.microchip.number").isEqualTo(earlier);
        requestEarlierMicrochipNumbers(customerServiceStaff, petId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$")
                .isEmpty();
        expectNoServicePerformed();
    }
}
