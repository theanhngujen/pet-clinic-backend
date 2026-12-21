package vn.phsms.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.clinics.ClinicsApi.addClosureDay;
import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestMarkPet;
import static vn.phsms.scheduling.SchedulingApi.TUESDAY_MORNING;
import static vn.phsms.scheduling.SchedulingApi.bookAppointment;
import static vn.phsms.scheduling.SchedulingApi.createBookableClinic;
import static vn.phsms.scheduling.SchedulingApi.expectRemainingCapacities;
import static vn.phsms.scheduling.SchedulingApi.requestBookAtFrontDesk;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/**
 * Every test starts at 09:00 in Vietnam on Monday 1 June 2026, with a Clinic that opens on Tuesday 2 June and a
 * Customer without a Customer Account who phones in to book for their Pet.
 */
class BookAppointmentAtFrontDeskTest extends ApiTest {

    private UUID grooming;
    private UUID clinicId;
    private RestTestClient staffMember;
    private UUID customerId;
    private UUID petId;

    @BeforeEach
    void customerWithoutAccountPhonesIn() {
        grooming = createUniqueServiceCategory();
        clinicId = createBookableClinic(asFirstAdmin(), grooming, 2, TUESDAY_MORNING);
        staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        customerId = createCustomer(staffMember, "Nguyễn Thị Hoa", uniquePhoneNumber());
        petId = addPetOfCustomer(staffMember, customerId, dog("Vàng"));
    }

    @Test
    void staff_book_for_the_pet_of_a_customer_without_an_account_and_take_one_place() {
        // given
        Map<String, Object> appointment = Map.of(
                "petId", petId, "serviceCategoryId", grooming, "startsAt", "2026-06-02T08:30", "note", "Sợ kim tiêm");

        // when
        var response = requestBookAtFrontDesk(staffMember, clinicId, appointment);

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.id")
                .isNotEmpty()
                .jsonPath("$.state")
                .isEqualTo("BOOKED")
                .jsonPath("$.startsAt")
                .isEqualTo("2026-06-02T08:30")
                .jsonPath("$.petId")
                .isEqualTo(petId.toString())
                .jsonPath("$.petName")
                .isEqualTo("Vàng")
                .jsonPath("$.customerId")
                .isEqualTo(customerId.toString())
                .jsonPath("$.customerName")
                .isEqualTo("Nguyễn Thị Hoa")
                .jsonPath("$.serviceCategoryId")
                .isEqualTo(grooming.toString())
                .jsonPath("$.note")
                .isEqualTo("Sợ kim tiêm");
        expectRemainingCapacities(staffMember, clinicId, grooming, 2, 1);
    }

    @Test
    void staff_cannot_book_at_another_clinic() {
        // given
        var staffOfAnotherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var response = requestBookAtFrontDesk(staffOfAnotherClinic, clinicId, petId, grooming, "2026-06-02T08:00");

        // then
        expectRefused(response, 403, "not-your-clinic");
        expectRemainingCapacities(staffMember, clinicId, grooming, 2, 2);
    }

    @Test
    void front_desk_and_app_share_the_places_of_a_time_slot() {
        // given
        var customer = signedInAs("CUSTOMER");
        bookAppointment(customer, addOwnPet(customer, dog("Mướp")), clinicId, grooming, "2026-06-02T08:00");
        var secondPetId = addPetOfCustomer(staffMember, customerId, dog("Đốm"));

        // when
        var lastPlace = requestBookAtFrontDesk(staffMember, clinicId, petId, grooming, "2026-06-02T08:00");
        var tooMany = requestBookAtFrontDesk(staffMember, clinicId, secondPetId, grooming, "2026-06-02T08:00");

        // then
        lastPlace.expectStatus().isCreated();
        expectRefused(tooMany, 409, "slot-full");
        expectRemainingCapacities(staffMember, clinicId, grooming, 0, 2);
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
            2026-06-02T09:00, Opening Hours
            2026-06-03T08:00, Opening Hours
            2026-06-09T08:00, Closure Day
            2026-06-02T08:15, half hour
            2026-05-26T08:00, already started
            2026-08-04T08:00, 60 days
            """)
    void time_slot_that_is_not_offered_is_refused_with_the_reason_at_the_front_desk(String startsAt, String reason) {
        // given
        addClosureDay(asFirstAdmin(), clinicId, "2026-06-09");

        // when
        var response = requestBookAtFrontDesk(staffMember, clinicId, petId, grooming, startsAt);

        // then
        response.expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("time-slot-not-offered")
                .jsonPath("$.detail")
                .value(detail -> assertThat(detail).asString().contains(reason));
    }

    @Test
    void pet_its_customer_booked_in_the_app_cannot_be_booked_again_in_the_same_time_slot() {
        // given
        var customer = signedInAs("CUSTOMER");
        var bookedPetId = addOwnPet(customer, dog("Mướp"));
        bookAppointment(customer, bookedPetId, clinicId, grooming, "2026-06-02T08:00");

        // when
        var sameTimeSlot = requestBookAtFrontDesk(staffMember, clinicId, bookedPetId, grooming, "2026-06-02T08:00");
        var nextTimeSlot = requestBookAtFrontDesk(staffMember, clinicId, bookedPetId, grooming, "2026-06-02T08:30");

        // then
        expectRefused(sameTimeSlot, 409, "pet-already-booked");
        nextTimeSlot.expectStatus().isCreated();
    }

    @Test
    void unknown_pet_or_pet_that_is_no_longer_active_cannot_be_booked_at_the_front_desk() {
        // given
        requestMarkPet(staffMember, petId, "mark-deceased").expectStatus().isOk();

        // when
        var deceased = requestBookAtFrontDesk(staffMember, clinicId, petId, grooming, "2026-06-02T08:00");
        var unknown = requestBookAtFrontDesk(staffMember, clinicId, UUID.randomUUID(), grooming, "2026-06-02T08:00");

        // then
        expectRefused(deceased, 409, "pet-not-active");
        expectRefused(unknown, 404, "pet-not-found");
    }

    @Test
    void note_longer_than_500_characters_is_refused_at_the_front_desk() {
        // given
        Map<String, Object> appointment = Map.of(
                "petId", petId, "serviceCategoryId", grooming, "startsAt", "2026-06-02T08:00", "note", "ă".repeat(501));

        // when
        var response = requestBookAtFrontDesk(staffMember, clinicId, appointment);

        // then
        expectRefused(response, 400, "validation-failed");
    }

    @Test
    void only_customer_service_staff_can_book_at_the_front_desk() {
        // given
        var veterinarian = asNewStaffMember("VETERINARIAN", clinicId);
        var customer = signedInAs("CUSTOMER");

        // when
        var byVeterinarian = requestBookAtFrontDesk(veterinarian, clinicId, petId, grooming, "2026-06-02T08:00");
        var byAdmin = requestBookAtFrontDesk(asFirstAdmin(), clinicId, petId, grooming, "2026-06-02T08:00");
        var byCustomer = requestBookAtFrontDesk(customer, clinicId, petId, grooming, "2026-06-02T08:00");

        // then
        expectForbidden(byVeterinarian);
        expectForbidden(byAdmin);
        expectForbidden(byCustomer);
    }
}
