package vn.phsms.visits;

import static vn.phsms.clinics.ClinicsApi.requestDeactivateClinic;
import static vn.phsms.scheduling.SchedulingApi.TUESDAY_MORNING;
import static vn.phsms.scheduling.SchedulingApi.bookAtFrontDesk;
import static vn.phsms.scheduling.SchedulingApi.checkIn;
import static vn.phsms.scheduling.SchedulingApi.createBookableClinic;
import static vn.phsms.visits.VisitsApi.CLINIC_VISITS;
import static vn.phsms.visits.VisitsApi.addAddendum;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestOpenVisits;
import static vn.phsms.visits.VisitsApi.requestStartVisit;
import static vn.phsms.visits.VisitsApi.requestVisitsOnDate;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;

/** Every test starts at 09:00 in Vietnam on Monday 1 June 2026 with a Clinic that has no Visits. */
class ListVisitsOfADayTest extends ApiTest {

    private UUID grooming;
    private UUID clinicId;
    private RestTestClient staffMember;
    private UUID veterinarianId;
    private UUID petId;

    @BeforeEach
    void customerBringsTheirPet() {
        grooming = createUniqueServiceCategory();
        clinicId = createBookableClinic(asFirstAdmin(), grooming, 1, TUESDAY_MORNING);
        staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        veterinarianId = createStaffMember("VETERINARIAN", clinicId).id();
        petId = addPetOfNewCustomer(staffMember);
    }

    @Test
    void list_has_the_open_and_the_completed_visits_of_the_date_earliest_started_first() {
        // given
        var completed = startVisit(staffMember, clinicId, petId, veterinarianId);
        clock.advance(Duration.ofMinutes(1));
        var open = startVisit(staffMember, clinicId, petId, veterinarianId);
        recordWeight(staffMember, completed, 4.35);
        completeVisit(staffMember, completed);

        // when
        var response = requestVisitsOnDate(staffMember, clinicId, "2026-06-01");

        // then
        expectVisits(response, completed, open)
                .jsonPath("$[0].state")
                .isEqualTo("COMPLETED")
                .jsonPath("$[1].state")
                .isEqualTo("OPEN");
    }

    @Test
    void list_has_visits_from_an_appointment_walk_ins_and_emergency_visits() {
        // given
        var appointmentId = bookAtFrontDesk(staffMember, clinicId, petId, grooming, "2026-06-02T08:00");
        checkIn(staffMember, appointmentId, veterinarianId);
        clock.advance(Duration.ofMinutes(1));
        startVisit(staffMember, clinicId, petId, veterinarianId);
        clock.advance(Duration.ofMinutes(1));
        requestStartVisit(staffMember, clinicId, petId, veterinarianId, true)
                .expectStatus()
                .isCreated();

        // when
        var response = requestVisitsOnDate(staffMember, clinicId, "2026-06-01");

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(3)
                .jsonPath("$[0].appointmentId")
                .isEqualTo(appointmentId.toString())
                .jsonPath("$[1].appointmentId")
                .isEmpty()
                .jsonPath("$[1].emergency")
                .isEqualTo(false)
                .jsonPath("$[2].emergency")
                .isEqualTo(true);
    }

    @Test
    void visit_has_the_same_fields_as_in_the_open_visits() {
        // given
        startVisitWithInternalNote(clinicId, petId);

        // when
        var response = requestVisitsOnDate(staffMember, clinicId, "2026-06-01");

        // then
        expectSameRecords(response, requestOpenVisits(staffMember, clinicId));
    }

    @Test
    void completed_visit_is_listed_once_with_all_its_addenda() {
        // given
        var visitId = startVisit(staffMember, clinicId, petId, veterinarianId);
        recordWeight(staffMember, visitId, 4.35);
        completeVisit(staffMember, visitId);
        var veterinarian = asNewStaffMember("VETERINARIAN", clinicId);
        addAddendum(veterinarian, visitId, "Lab result: negative");
        addAddendum(veterinarian, visitId, "Customer phoned: eating again");

        // when
        var response = requestVisitsOnDate(staffMember, clinicId, "2026-06-01");

        // then
        expectVisits(response, visitId)
                .jsonPath("$[0].medicalRecord.addenda.length()")
                .isEqualTo(2)
                .jsonPath("$[0].medicalRecord.addenda[0].text")
                .isEqualTo("Lab result: negative")
                .jsonPath("$[0].medicalRecord.addenda[1].text")
                .isEqualTo("Customer phoned: eating again");
    }

    /** The dates are those in Vietnam, where a day starts at 17:00 of the day before in UTC. */
    @Test
    void visits_started_just_before_and_just_after_midnight_are_on_different_dates() {
        // given
        var beforeMidnight = startVisitAt("2026-06-01T16:59:59.999999Z");
        var atMidnight = startVisitAt("2026-06-01T17:00:00Z");
        var beforeNextMidnight = startVisitAt("2026-06-02T16:59:59.999999Z");
        var atNextMidnight = startVisitAt("2026-06-02T17:00:00Z");
        var reader = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);

        // when
        var firstOfJune = requestVisitsOnDate(reader, clinicId, "2026-06-01");
        var secondOfJune = requestVisitsOnDate(reader, clinicId, "2026-06-02");
        var thirdOfJune = requestVisitsOnDate(reader, clinicId, "2026-06-03");

        // then
        expectVisits(firstOfJune, beforeMidnight);
        expectVisits(secondOfJune, atMidnight, beforeNextMidnight);
        expectVisits(thirdOfJune, atNextMidnight);
    }

    @Test
    void visit_completed_on_a_later_date_stays_on_the_date_it_started() {
        // given
        var visitId = startVisit(staffMember, clinicId, petId, veterinarianId);
        clock.advance(Duration.ofDays(1));
        var staffOfNextDay = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        recordWeight(staffOfNextDay, visitId, 4.35);
        completeVisit(staffOfNextDay, visitId);

        // when
        var startDate = requestVisitsOnDate(staffOfNextDay, clinicId, "2026-06-01");
        var completionDate = requestVisitsOnDate(staffOfNextDay, clinicId, "2026-06-02");

        // then
        expectVisits(startDate, visitId).jsonPath("$[0].completedAt").isEqualTo("2026-06-02T02:00:00Z");
        expectVisits(completionDate);
    }

    @Test
    void date_without_visits_has_an_empty_list() {
        // given
        startVisit(staffMember, clinicId, petId, veterinarianId);

        // when
        var response = requestVisitsOnDate(staffMember, clinicId, "2026-05-31");

        // then
        response.expectStatus().isOk().expectBody().json("[]", JsonCompareMode.STRICT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "01/06/2026", "2026-06-31", "today"})
    void malformed_date_is_refused(String date) {
        // when
        var response = requestVisitsOnDate(staffMember, clinicId, date);

        // then
        expectRefused(response, 400, "invalid-request");
    }

    @Test
    void missing_date_is_refused() {
        // when
        var response = staffMember.get().uri(CLINIC_VISITS, clinicId).exchange();

        // then
        expectRefused(response, 400, "invalid-request");
    }

    @Test
    void admin_and_veterinarian_read_the_visits_of_the_clinic_as_its_customer_service_staff_do() {
        // given
        startVisitWithInternalNote(clinicId, petId);
        var otherClinicId = createUniqueClinic();
        startVisitWithInternalNote(otherClinicId, petId);

        // when
        var forAdmin = requestVisitsOnDate(asFirstAdmin(), clinicId, "2026-06-01");
        var otherForAdmin = requestVisitsOnDate(asFirstAdmin(), otherClinicId, "2026-06-01");
        var forVeterinarian = requestVisitsOnDate(asNewStaffMember("VETERINARIAN", clinicId), clinicId, "2026-06-01");

        // then
        expectSameRecords(forAdmin, requestVisitsOnDate(staffMember, clinicId, "2026-06-01"));
        expectSameRecords(forVeterinarian, requestVisitsOnDate(staffMember, clinicId, "2026-06-01"));
        expectSameRecords(
                otherForAdmin,
                requestVisitsOnDate(
                        asNewStaffMember("CUSTOMER_SERVICE_STAFF", otherClinicId), otherClinicId, "2026-06-01"));
    }

    @Test
    void list_has_no_visits_of_another_clinic() {
        // given
        var visitId = startVisit(staffMember, clinicId, petId, veterinarianId);
        startVisitWithInternalNote(createUniqueClinic(), petId);

        // when
        var response = requestVisitsOnDate(asFirstAdmin(), clinicId, "2026-06-01");

        // then
        expectVisits(response, visitId);
    }

    @Test
    void admin_reads_the_visits_of_a_deactivated_clinic() {
        // given
        var visitId = startVisit(staffMember, clinicId, petId, veterinarianId);
        requestDeactivateClinic(asFirstAdmin(), clinicId).expectStatus().isOk();

        // when
        var response = requestVisitsOnDate(asFirstAdmin(), clinicId, "2026-06-01");

        // then
        expectVisits(response, visitId);
    }

    @Test
    void visits_of_an_unknown_clinic_are_not_found_for_an_admin() {
        // given
        var unknownClinicId = UUID.randomUUID();

        // when
        var response = requestVisitsOnDate(asFirstAdmin(), unknownClinicId, "2026-06-01");

        // then
        expectRefused(response, 404, "clinic-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN"})
    void staff_cannot_read_the_visits_of_another_clinic(String role) {
        // given
        var staffOfAnotherClinic = asNewStaffMember(role);

        // when
        var response = requestVisitsOnDate(staffOfAnotherClinic, clinicId, "2026-06-01");

        // then
        expectRefused(response, 403, "not-your-clinic");
    }

    @Test
    void customer_cannot_read_the_visits_of_a_clinic() {
        // given
        var customer = signedInAs("CUSTOMER");

        // when
        var response = requestVisitsOnDate(customer, clinicId, "2026-06-01");

        // then
        expectForbidden(response);
    }

    /** Starts a walk-in Visit at this instant, by staff who sign in then. */
    private UUID startVisitAt(String instant) {
        clock.set(Instant.parse(instant));
        return startVisit(asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId), clinicId, petId, veterinarianId);
    }

    /** Fails the test unless the list has exactly these Visits, in this order. */
    private static RestTestClient.BodyContentSpec expectVisits(ResponseSpec response, UUID... visitIds) {
        var body = response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(visitIds.length);
        for (var i = 0; i < visitIds.length; i++) {
            body.jsonPath("$[" + i + "].id").isEqualTo(visitIds[i].toString());
        }
        return body;
    }
}
