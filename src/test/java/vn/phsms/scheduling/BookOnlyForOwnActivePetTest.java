package vn.phsms.scheduling;

import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestMarkPet;
import static vn.phsms.scheduling.SchedulingApi.TUESDAY_MORNING;
import static vn.phsms.scheduling.SchedulingApi.bookAppointment;
import static vn.phsms.scheduling.SchedulingApi.createBookableClinic;
import static vn.phsms.scheduling.SchedulingApi.expectRefused;
import static vn.phsms.scheduling.SchedulingApi.requestBookAppointment;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.phsms.support.ApiTest;

/** Every test starts at 09:00 in Vietnam on Monday 1 June 2026; the Clinics open on Tuesday 2 June. */
class BookOnlyForOwnActivePetTest extends ApiTest {

    @Test
    void pet_of_another_customer_or_an_unknown_pet_is_answered_as_not_found() {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 2, TUESDAY_MORNING);
        var petOfAnother = addOwnPet(signedInAs("CUSTOMER"), dog("Vàng"));
        var customer = signedInAs("CUSTOMER");

        // when
        var another = requestBookAppointment(customer, petOfAnother, clinicId, grooming, "2026-06-02T08:00");
        var unknown = requestBookAppointment(customer, UUID.randomUUID(), clinicId, grooming, "2026-06-02T08:00");

        // then
        expectRefused(another, 404, "pet-not-found");
        expectRefused(unknown, 404, "pet-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"mark-deceased", "mark-no-longer-owned"})
    void pet_that_is_no_longer_active_cannot_be_booked(String stateChange) {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 2, TUESDAY_MORNING);
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));
        requestMarkPet(customer, petId, stateChange).expectStatus().isOk();

        // when
        var response = requestBookAppointment(customer, petId, clinicId, grooming, "2026-06-02T08:00");

        // then
        expectRefused(response, 409, "pet-not-active");
    }

    @Test
    void pet_booked_in_a_time_slot_cannot_be_booked_again_in_it_at_any_clinic_for_any_category() {
        // given
        var admin = asFirstAdmin();
        var grooming = createUniqueServiceCategory();
        var vaccination = createUniqueServiceCategory();
        var clinicId = createBookableClinic(admin, grooming, 2, TUESDAY_MORNING);
        var otherClinicId = createBookableClinic(admin, vaccination, 2, TUESDAY_MORNING);
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));
        bookAppointment(customer, petId, clinicId, grooming, "2026-06-02T08:00");

        // when
        var sameAgain = requestBookAppointment(customer, petId, clinicId, grooming, "2026-06-02T08:00");
        var elsewhere = requestBookAppointment(customer, petId, otherClinicId, vaccination, "2026-06-02T08:00");
        var nextTimeSlot = requestBookAppointment(customer, petId, clinicId, grooming, "2026-06-02T08:30");

        // then
        expectRefused(sameAgain, 409, "pet-already-booked");
        expectRefused(elsewhere, 409, "pet-already-booked");
        nextTimeSlot.expectStatus().isCreated();
    }

    @Test
    void two_pets_of_a_customer_can_be_booked_in_the_same_time_slot() {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 2, TUESDAY_MORNING);
        var customer = signedInAs("CUSTOMER");
        bookAppointment(customer, addOwnPet(customer, dog("Vàng")), clinicId, grooming, "2026-06-02T08:00");
        var secondPetId = addOwnPet(customer, dog("Đốm"));

        // when
        var response = requestBookAppointment(customer, secondPetId, clinicId, grooming, "2026-06-02T08:00");

        // then
        response.expectStatus().isCreated();
    }
}
