package vn.phsms.visits;

import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.finishSurgery;
import static vn.phsms.visits.VisitsApi.goOnWithoutAnesthesiaConsent;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestOpenVisits;
import static vn.phsms.visits.VisitsApi.requestPetVisits;
import static vn.phsms.visits.VisitsApi.requestVisitsOnDate;
import static vn.phsms.visits.VisitsApi.startSurgery;
import static vn.phsms.visits.VisitsApi.startVisit;
import static vn.phsms.visits.VisitsApi.surgeryTexts;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/**
 * Every test starts with a Pet whose first Visit, completed at one Clinic on Monday 1 June 2026, had two Surgeries, and
 * whose second Visit, at another Clinic a day later, is open with an unfinished one.
 */
class ReadSurgeriesOfPetTest extends ApiTest {

    private NewStaffMember firstSurgeon;
    private NewStaffMember secondSurgeon;
    private UUID petId;
    private UUID firstVisitId;
    private UUID removedSpleenId;
    private UUID removedToothId;
    private UUID secondClinicId;
    private UUID secondVisitId;
    private UUID unfinishedId;

    @BeforeEach
    void operateOnThePetAtTwoClinics() {
        var firstClinicId = createUniqueClinic();
        var staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", firstClinicId);
        firstSurgeon = createStaffMember("VETERINARIAN", firstClinicId);
        var signedInSurgeon = signedIn(signIn(firstSurgeon.username(), firstSurgeon.password()));
        petId = addPetOfNewCustomer(staffMember);
        firstVisitId = startVisit(staffMember, firstClinicId, petId, firstSurgeon.id());
        recordWeight(staffMember, firstVisitId, 4.35);
        goOnWithoutAnesthesiaConsent(signedInSurgeon, firstVisitId, "Bleeding heavily");
        clock.advance(Duration.ofMinutes(1));
        removedSpleenId = startSurgery(signedInSurgeon, firstVisitId);
        clock.advance(Duration.ofMinutes(5));
        removedToothId = startSurgery(signedInSurgeon, firstVisitId);
        finishSurgery(signedInSurgeon, firstVisitId, removedToothId, Map.of("description", "Removed a tooth"));
        clock.advance(Duration.ofMinutes(5));
        finishSurgery(signedInSurgeon, firstVisitId, removedSpleenId, surgeryTexts("Removed the spleen"));
        clock.advance(Duration.ofMinutes(1));
        completeVisit(staffMember, firstVisitId);

        clock.advance(Duration.ofDays(1));
        secondClinicId = createUniqueClinic();
        secondSurgeon = createStaffMember("VETERINARIAN", secondClinicId);
        var signedInSecondSurgeon = signedIn(signIn(secondSurgeon.username(), secondSurgeon.password()));
        secondVisitId = startVisit(
                asNewStaffMember("CUSTOMER_SERVICE_STAFF", secondClinicId), secondClinicId, petId, secondSurgeon.id());
        goOnWithoutAnesthesiaConsent(signedInSecondSurgeon, secondVisitId, "Bleeding heavily");
        clock.advance(Duration.ofMinutes(1));
        unfinishedId = startSurgery(signedInSecondSurgeon, secondVisitId);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN", "ADMIN"})
    void staff_of_any_clinic_and_admins_read_the_surgeries_of_a_pet_in_the_order_they_were_started(String role) {
        // given
        var staffOfNeitherClinic = signedInAs(role);

        // when
        var response = requestPetVisits(staffOfNeitherClinic, petId);

        // then
        expectRecords(response, secondVisitId, firstVisitId)
                .jsonPath("$[0].surgeries.length()")
                .isEqualTo(1)
                .jsonPath("$[0].surgeries[0].id")
                .isEqualTo(unfinishedId.toString())
                .jsonPath("$[0].surgeries[0].surgeonUsername")
                .isEqualTo(secondSurgeon.username())
                .jsonPath("$[0].surgeries[0].startedAt")
                .isEqualTo("2026-06-02T02:13:00Z")
                .jsonPath("$[0].surgeries[0].finishedAt")
                .isEmpty()
                .jsonPath("$[0].surgeries[0].description")
                .isEmpty()
                .jsonPath("$[1].surgeries.length()")
                .isEqualTo(2)
                .jsonPath("$[1].surgeries[0].id")
                .isEqualTo(removedSpleenId.toString())
                .jsonPath("$[1].surgeries[0].surgeonId")
                .isEqualTo(firstSurgeon.id().toString())
                .jsonPath("$[1].surgeries[0].surgeonUsername")
                .isEqualTo(firstSurgeon.username())
                .jsonPath("$[1].surgeries[0].startedAt")
                .isEqualTo("2026-06-01T02:01:00Z")
                .jsonPath("$[1].surgeries[0].finishedAt")
                .isEqualTo("2026-06-01T02:11:00Z")
                .jsonPath("$[1].surgeries[0].anesthetic")
                .isEqualTo("Isoflurane 2%")
                .jsonPath("$[1].surgeries[0].description")
                .isEqualTo("Removed the spleen")
                .jsonPath("$[1].surgeries[0].aftercare")
                .isEqualTo("Keep the wound dry for ten days")
                .jsonPath("$[1].surgeries[1].id")
                .isEqualTo(removedToothId.toString())
                .jsonPath("$[1].surgeries[1].description")
                .isEqualTo("Removed a tooth");
    }

    @Test
    void visits_of_the_clinic_show_their_surgeries_too() {
        // given
        RestTestClient colleague = asNewStaffMember("VETERINARIAN", secondClinicId);

        // when
        var open = requestOpenVisits(colleague, secondClinicId);
        var ofTheDay = requestVisitsOnDate(colleague, secondClinicId, "2026-06-02");

        // then
        expectRecords(open, secondVisitId).jsonPath("$[0].surgeries[0].id").isEqualTo(unfinishedId.toString());
        expectRecords(ofTheDay, secondVisitId).jsonPath("$[0].surgeries[0].id").isEqualTo(unfinishedId.toString());
    }

    @Test
    void visit_without_a_surgery_shows_an_empty_list() {
        // given
        var clinicId = createUniqueClinic();
        var staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        startWalkInVisitOfNewPet(staffMember, clinicId);

        // when
        var response = requestOpenVisits(staffMember, clinicId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[0].surgeries.length()")
                .isEqualTo(0);
    }
}
