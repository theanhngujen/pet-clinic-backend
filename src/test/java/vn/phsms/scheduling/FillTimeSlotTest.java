package vn.phsms.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.clinics.ClinicsApi.capacityOf;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.setOpeningHours;
import static vn.phsms.clinics.ClinicsApi.setSlotCapacities;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.scheduling.SchedulingApi.TUESDAY_MORNING;
import static vn.phsms.scheduling.SchedulingApi.bookAppointment;
import static vn.phsms.scheduling.SchedulingApi.createBookableClinic;
import static vn.phsms.scheduling.SchedulingApi.requestBookAppointment;
import static vn.phsms.scheduling.SchedulingApi.requestTimeSlots;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** Every test starts at 09:00 in Vietnam on Monday 1 June 2026; the Clinics open on Tuesday 2 June. */
class FillTimeSlotTest extends ApiTest {

    @Test
    void full_time_slot_refuses_booking_and_is_still_offered_with_no_remaining_capacity() {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 1, TUESDAY_MORNING);
        bookForNewCustomer(clinicId, grooming, "2026-06-02T08:00");
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));

        // when
        var response = requestBookAppointment(customer, petId, clinicId, grooming, "2026-06-02T08:00");

        // then
        expectRefused(response, 409, "slot-full");
        expectRemainingCapacities(customer, clinicId, grooming, 0, 1);
    }

    @Test
    void service_categories_of_a_clinic_fill_their_time_slots_separately() {
        // given
        var admin = asFirstAdmin();
        var grooming = createUniqueServiceCategory();
        var vaccination = createUniqueServiceCategory();
        var clinic = createClinic(admin, uniqueClinicName());
        var version = setOpeningHours(admin, clinic.id(), clinic.version(), TUESDAY_MORNING);
        setSlotCapacities(admin, clinic.id(), version, List.of(capacityOf(grooming, 1), capacityOf(vaccination, 1)));

        // when
        bookForNewCustomer(clinic.id(), grooming, "2026-06-02T08:00");

        // then
        expectRemainingCapacities(admin, clinic.id(), grooming, 0, 1);
        expectRemainingCapacities(admin, clinic.id(), vaccination, 1, 1);
    }

    @Test
    void slot_capacity_lowered_below_what_is_booked_leaves_no_remaining_capacity() {
        // given
        var admin = asFirstAdmin();
        var grooming = createUniqueServiceCategory();
        var clinic = createClinic(admin, uniqueClinicName());
        var opened = setOpeningHours(admin, clinic.id(), clinic.version(), TUESDAY_MORNING);
        var version = setSlotCapacities(admin, clinic.id(), opened, List.of(capacityOf(grooming, 3)));
        bookForNewCustomer(clinic.id(), grooming, "2026-06-02T08:00");
        bookForNewCustomer(clinic.id(), grooming, "2026-06-02T08:00");
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));

        // when
        setSlotCapacities(admin, clinic.id(), version, List.of(capacityOf(grooming, 1)));
        var response = requestBookAppointment(customer, petId, clinic.id(), grooming, "2026-06-02T08:00");

        // then
        expectRemainingCapacities(customer, clinic.id(), grooming, 0, 1);
        expectRefused(response, 409, "slot-full");
    }

    @RepeatedTest(5)
    void last_place_goes_to_exactly_one_of_the_customers_booking_at_once() throws Exception {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 2, TUESDAY_MORNING);
        bookForNewCustomer(clinicId, grooming, "2026-06-02T08:00");
        var bookings = new ArrayList<Callable<String>>();
        for (var i = 0; i < 4; i++) {
            var customer = signedInAs("CUSTOMER");
            var petId = addOwnPet(customer, dog("Vàng"));
            bookings.add(() -> stateOrCodeOfBooking(customer, petId, clinicId, grooming));
        }

        // when
        var answers = atOnce(bookings);

        // then
        assertThat(answers).containsExactlyInAnyOrder("BOOKED", "slot-full", "slot-full", "slot-full");
        expectRemainingCapacities(asFirstAdmin(), clinicId, grooming, 0, 2);
    }

    @RepeatedTest(5)
    void pet_booked_twice_at_once_takes_one_place() throws Exception {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 3, TUESDAY_MORNING);
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));
        Callable<String> booking = () -> stateOrCodeOfBooking(customer, petId, clinicId, grooming);

        // when
        var answers = atOnce(List.of(booking, booking));

        // then
        assertThat(answers).containsExactlyInAnyOrder("BOOKED", "pet-already-booked");
        expectRemainingCapacities(customer, clinicId, grooming, 2, 3);
    }

    /** Books an Appointment for the Pet of a new Customer, failing the test if it is refused. */
    private void bookForNewCustomer(UUID clinicId, UUID serviceCategoryId, String startsAt) {
        var customer = signedInAs("CUSTOMER");
        bookAppointment(customer, addOwnPet(customer, dog("Mướp")), clinicId, serviceCategoryId, startsAt);
    }

    /** Books the 08:00 Time Slot and returns the state of the Appointment, or the error code when it is refused. */
    private static String stateOrCodeOfBooking(
            RestTestClient customer, UUID petId, UUID clinicId, UUID serviceCategoryId) {
        var answer = requestBookAppointment(customer, petId, clinicId, serviceCategoryId, "2026-06-02T08:00")
                .returnResult(StateOrCode.class)
                .getResponseBody();
        return answer.code() == null ? answer.state() : answer.code();
    }

    /** Runs the requests on one thread each, started together, and returns their results. */
    private static List<String> atOnce(List<Callable<String>> requests) throws Exception {
        var start = new CyclicBarrier(requests.size());
        try (var threads = Executors.newFixedThreadPool(requests.size())) {
            var running = new ArrayList<Future<String>>();
            for (var request : requests) {
                running.add(threads.submit(() -> {
                    start.await();
                    return request.call();
                }));
            }
            var results = new ArrayList<String>();
            for (var result : running) {
                results.add(result.get());
            }
            return results;
        }
    }

    /** Fails the test unless the 08:00 and 08:30 Time Slots are offered with these remaining capacities. */
    private static void expectRemainingCapacities(
            RestTestClient client, UUID clinicId, UUID serviceCategoryId, int atEight, int atHalfPastEight) {
        requestTimeSlots(client, clinicId, "2026-06-02", serviceCategoryId)
                .expectStatus()
                .isOk()
                .expectBody()
                .json("""
                        [
                          {"startsAt": "2026-06-02T08:00", "remainingCapacity": %d},
                          {"startsAt": "2026-06-02T08:30", "remainingCapacity": %d}
                        ]
                        """.formatted(atEight, atHalfPastEight), JsonCompareMode.STRICT);
    }

    /** The state of a booked Appointment, or the error code of a refusal. */
    private record StateOrCode(String state, String code) {}
}
