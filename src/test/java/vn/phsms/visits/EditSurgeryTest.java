package vn.phsms.visits;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.visits.VisitsApi.finishSurgery;
import static vn.phsms.visits.VisitsApi.goOnWithoutAnesthesiaConsent;
import static vn.phsms.visits.VisitsApi.requestEditSurgery;
import static vn.phsms.visits.VisitsApi.startSurgery;
import static vn.phsms.visits.VisitsApi.startVisit;
import static vn.phsms.visits.VisitsApi.surgeryTexts;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/**
 * Every test starts at 09:10 in Vietnam on Monday 1 June 2026, with a Surgery started at 09:00 and finished at 09:05,
 * at version 1, at an open Visit that is assigned to a colleague of the surgeon.
 */
@ExtendWith(OutputCaptureExtension.class)
class EditSurgeryTest extends ApiTest {

    private static final long VERSION = 1;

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
    void finishSurgeryAtWalkInVisit() {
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
        finishSurgery(signedInSurgeon, visitId, surgeryId, surgeryTexts("Removed the spleen"));
        clock.advance(Duration.ofMinutes(5));
    }

    @Test
    void surgeon_replaces_the_texts_of_a_finished_surgery() {
        // given
        Map<String, Object> texts = Map.of(
                "description", " Removed the spleen and a cyst ", "aftercare", "Keep the wound dry for two weeks");

        // when
        var response = requestEditSurgery(signedInSurgeon, visitId, surgeryId, texts, VERSION);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.id")
                .isEqualTo(surgeryId.toString())
                .jsonPath("$.finishedAt")
                .isEqualTo("2026-06-01T02:05:00Z")
                .jsonPath("$.anesthetic")
                .value(anesthetic -> assertThat(anesthetic).isNull())
                .jsonPath("$.description")
                .isEqualTo("Removed the spleen and a cyst")
                .jsonPath("$.aftercare")
                .isEqualTo("Keep the wound dry for two weeks")
                .jsonPath("$.writtenBy")
                .isEqualTo(surgeon.id().toString())
                .jsonPath("$.version")
                .isEqualTo(2);
    }

    @Test
    void edit_based_on_an_outdated_version_is_refused() {
        // given
        requestEditSurgery(signedInSurgeon, visitId, surgeryId, surgeryTexts("Removed the spleen and a cyst"), VERSION)
                .expectStatus()
                .isOk();

        // when
        var outdated = requestEditSurgery(
                signedInSurgeon, visitId, surgeryId, surgeryTexts("Removed the spleen only"), VERSION);

        // then
        expectRefused(outdated, 409, "concurrent-modification");
    }

    @Test
    void surgery_is_edited_only_once_it_is_finished() {
        // given
        var unfinished = startSurgery(signedInSurgeon, visitId);

        // when
        var response = requestEditSurgery(signedInSurgeon, visitId, unfinished, surgeryTexts("Removed a tooth"), 0);

        // then
        expectRefused(response, 409, "surgery-not-finished");
    }

    @Test
    void another_veterinarian_cannot_edit_the_surgery_while_the_surgeon_works_at_the_clinic() {
        // when
        var response = requestEditSurgery(
                signedInColleague, visitId, surgeryId, surgeryTexts("Removed the spleen and a cyst"), VERSION);

        // then
        expectRefused(response, 403, "not-surgeon");
    }

    @Test
    void edit_carries_what_was_done_and_the_version_last_read() {
        // when
        var withoutVersion =
                requestEditSurgery(signedInSurgeon, visitId, surgeryId, surgeryTexts("Removed the spleen"));
        var withoutDescription =
                requestEditSurgery(signedInSurgeon, visitId, surgeryId, Map.of("aftercare", "Rest"), VERSION);
        var blankDescription =
                requestEditSurgery(signedInSurgeon, visitId, surgeryId, Map.of("description", " "), VERSION);

        // then
        expectInvalid(withoutVersion, "version");
        expectInvalid(withoutDescription, "description");
        expectInvalid(blankDescription, "description");
    }

    @ParameterizedTest
    @ValueSource(strings = {"anesthetic", "description", "aftercare"})
    void each_text_of_a_surgery_still_has_at_most_4000_characters(String text) {
        // given
        var texts = new HashMap<>(surgeryTexts("Removed the spleen"));
        texts.put(text, "a".repeat(4001));

        // when
        var response = requestEditSurgery(signedInSurgeon, visitId, surgeryId, texts, VERSION);

        // then
        expectInvalid(response, text);
    }

    @Test
    void surgery_is_edited_only_through_its_own_visit() {
        // given
        var anotherVisitId = startVisit(customerServiceStaff, clinicId, petId, colleague.id());
        var texts = surgeryTexts("Removed the spleen and a cyst");

        // when
        var throughAnotherVisit = requestEditSurgery(signedInSurgeon, anotherVisitId, surgeryId, texts, VERSION);
        var atAnotherClinic = requestEditSurgery(asNewStaffMember("VETERINARIAN"), visitId, surgeryId, texts, VERSION);

        // then
        expectRefused(throughAnotherVisit, 404, "surgery-not-found");
        expectRefused(atAnotherClinic, 404, "visit-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "ADMIN", "CUSTOMER"})
    void only_veterinarians_edit_a_surgery(String role) {
        // given
        var notAVeterinarian = role.equals("CUSTOMER_SERVICE_STAFF") ? customerServiceStaff : signedInAs(role);

        // when
        var response = requestEditSurgery(
                notAVeterinarian, visitId, surgeryId, surgeryTexts("Removed the spleen and a cyst"), VERSION);

        // then
        expectForbidden(response);
    }

    @Test
    void texts_of_a_surgery_are_never_logged_when_they_are_edited(CapturedOutput output) {
        // given
        var secret = UUID.randomUUID().toString();
        Map<String, Object> texts = Map.of(
                "anesthetic", "Anesthetic " + secret,
                "description", "Description " + secret,
                "aftercare", "Aftercare " + secret);

        // when
        requestEditSurgery(signedInSurgeon, visitId, surgeryId, texts, VERSION)
                .expectStatus()
                .isOk();

        // then
        assertThat(output.getAll())
                .contains("edited Surgery " + surgeryId + " at Visit " + visitId)
                .doesNotContain(secret);
    }
}
