package vn.phsms.scheduling;

import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.scheduling.SchedulingApi.TUESDAY_MORNING;
import static vn.phsms.scheduling.SchedulingApi.awaitAppointmentState;
import static vn.phsms.scheduling.SchedulingApi.bookAtFrontDesk;
import static vn.phsms.scheduling.SchedulingApi.checkIn;
import static vn.phsms.scheduling.SchedulingApi.createBookableClinic;
import static vn.phsms.scheduling.SchedulingApi.expectRemainingCapacities;
import static vn.phsms.scheduling.SchedulingApi.requestBookAtFrontDesk;
import static vn.phsms.scheduling.SchedulingApi.requestCheckIn;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/**
 * Every test starts at 09:00 in Vietnam on Monday 1 June 2026, with an Appointment for Tuesday 2 June at 08:00, in one
 * of the two places of that Time Slot, that was checked in. The Appointment follows its Visit shortly after, so the
 * tests wait for it.
 */
class CompleteCheckedInAppointmentTest extends ApiTest {

    private UUID grooming;
    private UUID clinicId;
    private RestTestClient staffMember;
    private UUID veterinarianId;
    private UUID petId;
    private UUID appointmentId;
    private UUID visitId;

    @BeforeEach
    void checkInAppointmentAtEight() {
        grooming = createUniqueServiceCategory();
        clinicId = createBookableClinic(asFirstAdmin(), grooming, 2, TUESDAY_MORNING);
        staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        veterinarianId = createStaffMember("VETERINARIAN", clinicId).id();
        petId = addPetOfCustomer(
                staffMember, createCustomer(staffMember, "Nguyễn Thị Hoa", uniquePhoneNumber()), dog("Vàng"));
        appointmentId = bookAtFrontDesk(staffMember, clinicId, petId, grooming, "2026-06-02T08:00");
        visitId = checkIn(staffMember, appointmentId, veterinarianId);
    }

    @Test
    void completing_the_visit_completes_its_appointment_and_frees_one_place() {
        // given
        recordWeight(staffMember, visitId, 4.35);
        expectRemainingCapacities(staffMember, clinicId, grooming, 1, 2);

        // when
        completeVisit(staffMember, visitId);

        // then
        awaitAppointmentState(staffMember, clinicId, "2026-06-02", appointmentId, "COMPLETED");
        expectRemainingCapacities(staffMember, clinicId, grooming, 2, 2);
    }

    @Test
    void completed_appointment_cannot_be_checked_in_again_but_its_pet_can_be_booked_again() {
        // given
        recordWeight(staffMember, visitId, 4.35);
        completeVisit(staffMember, visitId);
        awaitAppointmentState(staffMember, clinicId, "2026-06-02", appointmentId, "COMPLETED");

        // when
        var checkIn = requestCheckIn(staffMember, appointmentId, veterinarianId);
        var sameTimeSlot = requestBookAtFrontDesk(staffMember, clinicId, petId, grooming, "2026-06-02T08:00");

        // then
        expectRefused(checkIn, 409, "appointment-not-booked");
        sameTimeSlot.expectStatus().isCreated();
    }

    @Test
    void completing_a_walk_in_visit_frees_no_place() {
        // given
        var walkInVisitId = startVisit(staffMember, clinicId, petId, veterinarianId);
        var nextAppointmentId = bookAtFrontDesk(staffMember, clinicId, petId, grooming, "2026-06-02T08:30");
        recordWeight(staffMember, walkInVisitId, 4.35);
        recordWeight(staffMember, visitId, 4.35);

        // when
        completeVisit(staffMember, walkInVisitId);
        completeVisit(staffMember, visitId);

        // then
        awaitAppointmentState(staffMember, clinicId, "2026-06-02", appointmentId, "COMPLETED");
        awaitAppointmentState(staffMember, clinicId, "2026-06-02", nextAppointmentId, "BOOKED");
        expectRemainingCapacities(staffMember, clinicId, grooming, 2, 1);
    }
}
