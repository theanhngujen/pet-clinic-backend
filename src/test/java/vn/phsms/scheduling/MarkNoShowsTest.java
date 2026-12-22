package vn.phsms.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.scheduling.SchedulingApi.TUESDAY_MORNING;
import static vn.phsms.scheduling.SchedulingApi.awaitAppointmentState;
import static vn.phsms.scheduling.SchedulingApi.bookAtFrontDesk;
import static vn.phsms.scheduling.SchedulingApi.checkIn;
import static vn.phsms.scheduling.SchedulingApi.checkInStateOrCode;
import static vn.phsms.scheduling.SchedulingApi.createBookableClinic;
import static vn.phsms.scheduling.SchedulingApi.expectRemainingCapacities;
import static vn.phsms.scheduling.SchedulingApi.requestCancelAppointment;
import static vn.phsms.scheduling.SchedulingApi.requestDailySchedule;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.recordWeight;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/**
 * Every test starts at 09:00 in Vietnam on Monday 1 June 2026, with a Booked Appointment for Tuesday 2 June at 08:00 in
 * one of the two places of that Time Slot.
 */
class MarkNoShowsTest extends ApiTest {

    /** 08:30 in Vietnam: 30 minutes after the Time Slot of the Appointment started. */
    private static final Instant HALF_PAST_EIGHT = Instant.parse("2026-06-02T01:30:00Z");

    private UUID grooming;
    private UUID clinicId;
    private RestTestClient staffMember;
    private UUID appointmentId;

    @BeforeEach
    void bookAppointmentAtEight() {
        grooming = createUniqueServiceCategory();
        clinicId = createBookableClinic(asFirstAdmin(), grooming, 2, TUESDAY_MORNING);
        staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        appointmentId = bookForAnotherPet("2026-06-02T08:00");
    }

    @Test
    void appointment_still_booked_30_minutes_after_its_time_slot_started_becomes_a_no_show() {
        // given
        clock.set(HALF_PAST_EIGHT);

        // when
        markNoShows();

        // then
        expectState(appointmentId, "NO_SHOW");
    }

    @Test
    void marking_no_shows_twice_frees_the_place_in_the_time_slot_once() {
        // given
        var checkedInId = bookForAnotherPet("2026-06-02T08:00");
        checkIn(
                staffMember,
                checkedInId,
                createStaffMember("VETERINARIAN", clinicId).id());
        clock.set(HALF_PAST_EIGHT);

        // when
        markNoShows();
        markNoShows();

        // then
        expectState(appointmentId, "NO_SHOW");
        expectRemainingCapacities(staffMember, clinicId, grooming, 1, 2);
    }

    @Test
    void appointment_less_than_30_minutes_past_the_start_of_its_time_slot_stays_booked() {
        // given
        clock.set(HALF_PAST_EIGHT.minusSeconds(1));

        // when
        markNoShows();

        // then
        expectState(appointmentId, "BOOKED");
        expectRemainingCapacities(staffMember, clinicId, grooming, 1, 2);
    }

    @Test
    void checked_in_cancelled_and_completed_appointments_never_become_no_shows() {
        // given
        var veterinarianId = createStaffMember("VETERINARIAN", clinicId).id();
        var checkedInId = appointmentId;
        checkIn(staffMember, checkedInId, veterinarianId);
        var cancelledId = bookForAnotherPet("2026-06-02T08:30");
        requestCancelAppointment(staffMember, cancelledId, "Khách gọi điện báo bận")
                .expectStatus()
                .isOk();
        var completedId = bookForAnotherPet("2026-06-02T08:30");
        var visitId = checkIn(staffMember, completedId, veterinarianId);
        recordWeight(staffMember, visitId, 4.5);
        completeVisit(staffMember, visitId);
        awaitAppointmentState(staffMember, clinicId, "2026-06-02", completedId, "COMPLETED");
        clock.set(HALF_PAST_EIGHT.plus(Duration.ofDays(1)));

        // when
        markNoShows();

        // then
        expectState(checkedInId, "CHECKED_IN");
        expectState(cancelledId, "CANCELLED");
        expectState(completedId, "COMPLETED");
        expectRemainingCapacities(staffMember, clinicId, grooming, 1, 2);
    }

    /** Several are checked in, so that some are while the job is between reading the Appointments and saving them. */
    @RepeatedTest(5)
    void appointments_checked_in_while_no_shows_are_marked_are_either_one_or_the_other() throws Exception {
        // given
        var places = 8;
        var busyClinicId = createBookableClinic(asFirstAdmin(), grooming, places, TUESDAY_MORNING);
        var veterinarianId = createStaffMember("VETERINARIAN", busyClinicId).id();
        var bookingStaffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", busyClinicId);
        var appointmentIds = Stream.generate(() -> addPetOfNewCustomer(bookingStaffMember))
                .limit(places)
                .map(petId -> bookAtFrontDesk(bookingStaffMember, busyClinicId, petId, grooming, "2026-06-02T08:00"))
                .toList();
        clock.set(HALF_PAST_EIGHT);
        var staffMemberAtWork = asNewStaffMember("CUSTOMER_SERVICE_STAFF", busyClinicId);
        var requests = new ArrayList<Callable<String>>();
        requests.add(() -> {
            markNoShows();
            return "marked";
        });
        for (var id : appointmentIds) {
            requests.add(() -> checkInStateOrCode(staffMemberAtWork, id, veterinarianId));
        }

        // when
        var answers = atOnce(requests);

        // then
        var checkInAnswers = answers.subList(1, answers.size());
        assertThat(checkInAnswers).isSubsetOf("CHECKED_IN", "concurrent-modification", "appointment-not-booked");
        clock.set(DEFAULT_NOW);
        var dailySchedule = requestDailySchedule(bookingStaffMember, busyClinicId, "2026-06-02")
                .expectStatus()
                .isOk()
                .expectBody();
        for (var i = 0; i < places; i++) {
            dailySchedule
                    .jsonPath("$[*].appointments[?(@.id == '" + appointmentIds.get(i) + "')].state")
                    .isEqualTo(List.of(checkInAnswers.get(i).equals("CHECKED_IN") ? "CHECKED_IN" : "NO_SHOW"));
        }
        var checkedIn = Collections.frequency(checkInAnswers, "CHECKED_IN");
        expectRemainingCapacities(bookingStaffMember, busyClinicId, grooming, places - checkedIn, places);
    }

    private UUID bookForAnotherPet(String startsAt) {
        return bookAtFrontDesk(staffMember, clinicId, addPetOfNewCustomer(staffMember), grooming, startsAt);
    }

    private void markNoShows() {
        runJob("NoShowJob.markNoShows");
    }

    /** Reads the state with the clock set back, when the access token of the staff member is still valid. */
    private void expectState(UUID id, String state) {
        clock.set(DEFAULT_NOW);
        requestDailySchedule(staffMember, clinicId, "2026-06-02")
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[*].appointments[?(@.id == '" + id + "')].state")
                .isEqualTo(List.of(state));
    }
}
