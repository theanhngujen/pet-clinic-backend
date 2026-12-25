package vn.phsms.visits;

import static java.util.Collections.nCopies;
import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.visits.VisitsApi.finishSurgery;
import static vn.phsms.visits.VisitsApi.goOnWithoutAnesthesiaConsent;
import static vn.phsms.visits.VisitsApi.requestFinishSurgery;
import static vn.phsms.visits.VisitsApi.startSurgery;
import static vn.phsms.visits.VisitsApi.startVisit;
import static vn.phsms.visits.VisitsApi.surgeryTexts;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;

/**
 * Every test starts at 09:05 in Vietnam on Monday 1 June 2026, with a Surgery started at 09:00 at an open Visit that is
 * assigned to a colleague of the surgeon.
 */
@ExtendWith(OutputCaptureExtension.class)
class FinishSurgeryTest extends ApiTest {

    private UUID clinicId;
    private RestTestClient customerServiceStaff;
    private NewStaffMember colleague;
    private RestTestClient signedInColleague;
    private NewStaffMember surgeon;
    private RestTestClient signedInSurgeon;
    private UUID petId;
    private UUID visitId;
    private UUID surgeryId;

    @BeforeEach
    void startSurgeryAtWalkInVisit() {
        clinicId = createUniqueClinic();
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        colleague = createStaffMember("VETERINARIAN", clinicId);
        signedInColleague = signedIn(signIn(colleague.username(), colleague.password()));
        surgeon = createStaffMember("VETERINARIAN", clinicId);
        signedInSurgeon = signedIn(signIn(surgeon.username(), surgeon.password()));
        petId = addPetOfNewCustomer(customerServiceStaff);
        visitId = startVisit(customerServiceStaff, clinicId, petId, colleague.id());
        goOnWithoutAnesthesiaConsent(signedInSurgeon, visitId, "Bleeding heavily");
        surgeryId = startSurgery(signedInSurgeon, visitId);
        clock.advance(Duration.ofMinutes(5));
    }

    @Test
    void surgeon_finishes_a_surgery_with_the_anesthetic_what_was_done_and_the_aftercare() {
        // given
        Map<String, Object> texts = Map.of(
                "anesthetic", " Isoflurane 2% ",
                "description", "\nRemoved the spleen\nClosed in three layers ",
                "aftercare", " Keep the wound dry for ten days\n");

        // when
        var response = requestFinishSurgery(signedInSurgeon, visitId, surgeryId, texts);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.id")
                .isEqualTo(surgeryId.toString())
                .jsonPath("$.surgeonId")
                .isEqualTo(surgeon.id().toString())
                .jsonPath("$.startedAt")
                .isEqualTo("2026-06-01T02:00:00Z")
                .jsonPath("$.finishedAt")
                .isEqualTo("2026-06-01T02:05:00Z")
                .jsonPath("$.anesthetic")
                .isEqualTo("Isoflurane 2%")
                .jsonPath("$.description")
                .isEqualTo("Removed the spleen\nClosed in three layers")
                .jsonPath("$.aftercare")
                .isEqualTo("Keep the wound dry for ten days")
                .jsonPath("$.writtenBy")
                .isEqualTo(surgeon.id().toString())
                .jsonPath("$.writtenByUsername")
                .isEqualTo(surgeon.username())
                .jsonPath("$.version")
                .isEqualTo(1);
    }

    @Test
    void only_what_was_done_is_required() {
        // given
        var anotherSurgeryId = startSurgery(signedInSurgeon, visitId);

        // when
        var leftOut =
                requestFinishSurgery(signedInSurgeon, visitId, surgeryId, Map.of("description", "Removed the spleen"));
        var blank = requestFinishSurgery(
                signedInSurgeon,
                visitId,
                anotherSurgeryId,
                Map.of("anesthetic", " ", "description", "Removed a tooth", "aftercare", "\n"));

        // then
        for (var response : new ResponseSpec[] {leftOut, blank}) {
            response.expectStatus()
                    .isOk()
                    .expectBody()
                    .jsonPath("$.finishedAt")
                    .isNotEmpty()
                    .jsonPath("$.anesthetic")
                    .value(anesthetic -> assertThat(anesthetic).isNull())
                    .jsonPath("$.aftercare")
                    .value(aftercare -> assertThat(aftercare).isNull());
        }
    }

    @Test
    void surgery_is_not_finished_without_what_was_done() {
        // when
        var leftOut = requestFinishSurgery(signedInSurgeon, visitId, surgeryId, Map.of("aftercare", "Rest"));
        var blank = requestFinishSurgery(signedInSurgeon, visitId, surgeryId, Map.of("description", " \n"));

        // then
        for (var response : new ResponseSpec[] {leftOut, blank}) {
            expectInvalid(response, "description");
        }
        finishSurgery(signedInSurgeon, visitId, surgeryId, surgeryTexts("Removed the spleen"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"anesthetic", "description", "aftercare"})
    void each_text_of_a_surgery_has_at_most_4000_characters(String text) {
        // given
        var texts = new HashMap<>(surgeryTexts("Removed the spleen"));
        texts.put(text, "a".repeat(4001));

        // when
        var response = requestFinishSurgery(signedInSurgeon, visitId, surgeryId, texts);

        // then
        expectInvalid(response, text);
    }

    @Test
    void another_veterinarian_cannot_finish_the_surgery_while_the_surgeon_works_at_the_clinic() {
        // when
        var response = requestFinishSurgery(signedInColleague, visitId, surgeryId, surgeryTexts("Removed the spleen"));

        // then
        expectRefused(response, 403, "not-surgeon");
    }

    @Test
    void finished_surgery_is_not_finished_again() {
        // given
        finishSurgery(signedInSurgeon, visitId, surgeryId, surgeryTexts("Removed the spleen"));

        // when
        var response = requestFinishSurgery(signedInSurgeon, visitId, surgeryId, surgeryTexts("Removed a tooth"));

        // then
        expectRefused(response, 409, "surgery-already-finished");
    }

    @Test
    void surgery_open_overnight_is_finished_the_next_day() {
        // given
        clock.advance(Duration.ofDays(1));
        var surgeonTheNextDay = signedIn(signIn(surgeon.username(), surgeon.password()));

        // when
        var response = requestFinishSurgery(surgeonTheNextDay, visitId, surgeryId, surgeryTexts("Removed the spleen"));

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.startedAt")
                .isEqualTo("2026-06-01T02:00:00Z")
                .jsonPath("$.finishedAt")
                .isEqualTo("2026-06-02T02:05:00Z");
    }

    @Test
    void surgery_is_reached_only_through_its_own_visit() {
        // given
        var anotherVisitId = startVisit(customerServiceStaff, clinicId, petId, colleague.id());
        var texts = surgeryTexts("Removed the spleen");

        // when
        var throughAnotherVisit = requestFinishSurgery(signedInSurgeon, anotherVisitId, surgeryId, texts);
        var unknownSurgery = requestFinishSurgery(signedInSurgeon, visitId, UUID.randomUUID(), texts);
        var atAnotherClinic = requestFinishSurgery(asNewStaffMember("VETERINARIAN"), visitId, surgeryId, texts);
        var unknownVisit = requestFinishSurgery(signedInSurgeon, UUID.randomUUID(), surgeryId, texts);

        // then
        expectRefused(throughAnotherVisit, 404, "surgery-not-found");
        expectRefused(unknownSurgery, 404, "surgery-not-found");
        expectRefused(atAnotherClinic, 404, "visit-not-found");
        expectRefused(unknownVisit, 404, "visit-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "ADMIN", "CUSTOMER"})
    void only_veterinarians_finish_a_surgery(String role) {
        // given
        var notAVeterinarian = role.equals("CUSTOMER_SERVICE_STAFF") ? customerServiceStaff : signedInAs(role);

        // when
        var response = requestFinishSurgery(notAVeterinarian, visitId, surgeryId, surgeryTexts("Removed the spleen"));

        // then
        expectForbidden(response);
    }

    @Test
    void texts_of_a_surgery_are_never_logged_when_it_is_finished(CapturedOutput output) {
        // given
        var secret = UUID.randomUUID().toString();
        Map<String, Object> texts = Map.of(
                "anesthetic", "Anesthetic " + secret,
                "description", "Description " + secret,
                "aftercare", "Aftercare " + secret);

        // when
        finishSurgery(signedInSurgeon, visitId, surgeryId, texts);

        // then
        assertThat(output.getAll())
                .contains("finished Surgery " + surgeryId + " at Visit " + visitId)
                .doesNotContain(secret);
    }

    @RepeatedTest(value = 5, failureThreshold = 1)
    void only_the_first_of_several_requests_to_finish_a_surgery_counts() throws Exception {
        // given
        Callable<String> finishing = () ->
                codeOf(requestFinishSurgery(signedInSurgeon, visitId, surgeryId, surgeryTexts("Removed the spleen")));

        // when
        var answers = atOnce(nCopies(4, finishing));

        // then
        assertThat(answers)
                .containsExactlyInAnyOrderElementsOf(List.of(
                        "accepted",
                        "surgery-already-finished",
                        "surgery-already-finished",
                        "surgery-already-finished"));
    }
}
