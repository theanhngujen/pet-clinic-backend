package vn.phsms.scheduling;

import static vn.phsms.catalog.CatalogApi.createServiceCategory;
import static vn.phsms.catalog.CatalogApi.requestRenameServiceCategory;
import static vn.phsms.catalog.CatalogApi.uniqueServiceCategoryName;
import static vn.phsms.clinics.ClinicsApi.addClosureDay;
import static vn.phsms.clinics.ClinicsApi.capacityOf;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.openOn;
import static vn.phsms.clinics.ClinicsApi.requestEditClinic;
import static vn.phsms.clinics.ClinicsApi.setOpeningHours;
import static vn.phsms.clinics.ClinicsApi.setSlotCapacities;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestEditPet;
import static vn.phsms.customers.PetsApi.versionOf;
import static vn.phsms.scheduling.SchedulingApi.OWN_APPOINTMENTS;
import static vn.phsms.scheduling.SchedulingApi.TUESDAY_MORNING;
import static vn.phsms.scheduling.SchedulingApi.bookAppointment;
import static vn.phsms.scheduling.SchedulingApi.createBookableClinic;
import static vn.phsms.scheduling.SchedulingApi.requestBookAppointment;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;

/** Every test starts at 09:00 in Vietnam on Monday 1 June 2026. */
class ListOwnAppointmentsTest extends ApiTest {

    private static final String UPCOMING = OWN_APPOINTMENTS + "/upcoming";
    private static final String PAST = OWN_APPOINTMENTS + "/past";

    @Test
    void appointment_moves_from_upcoming_to_past_when_its_time_slot_starts() {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 2, TUESDAY_MORNING);
        var phoneNumber = uniquePhoneNumber();
        var customer = signedIn(signInCustomer(phoneNumber));
        var petId = addOwnPet(customer, dog("Vàng"));
        bookAppointment(customer, petId, clinicId, grooming, "2026-06-09T08:00");
        bookAppointment(customer, petId, clinicId, grooming, "2026-06-02T08:30");
        bookAppointment(customer, petId, clinicId, grooming, "2026-06-02T08:00");

        // when
        var upcomingAtFirst = requestUpcoming(customer);
        var pastAtFirst = requestPast(customer, 0);
        clock.set(Instant.parse("2026-06-02T01:30:00Z")); // 08:30 in Vietnam
        var customerLater = signedIn(signInCustomer(phoneNumber));
        var upcomingLater = requestUpcoming(customerLater);
        var pastLater = requestPast(customerLater, 0);

        // then
        expectStartsAt(upcomingAtFirst, "$", "2026-06-02T08:00", "2026-06-02T08:30", "2026-06-09T08:00");
        expectStartsAt(pastAtFirst, "$.appointments");
        expectStartsAt(upcomingLater, "$", "2026-06-09T08:00");
        expectStartsAt(pastLater, "$.appointments", "2026-06-02T08:30", "2026-06-02T08:00");
    }

    @Test
    void past_appointments_come_latest_first_in_pages_of_20_and_upcoming_ones_all_at_once() {
        // given
        var grooming = createUniqueServiceCategory();
        var allDay = List.of(openOn("TUESDAY", "08:00", "19:00"));
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 1, allDay);
        var phoneNumber = uniquePhoneNumber();
        var customer = signedIn(signInCustomer(phoneNumber));
        var petId = addOwnPet(customer, dog("Vàng"));
        var starts = Stream.iterate(LocalDateTime.parse("2026-06-02T08:00"), start -> start.plusMinutes(30))
                .limit(22)
                .map(LocalDateTime::toString)
                .toList();
        starts.forEach(start -> bookAppointment(customer, petId, clinicId, grooming, start));
        var latestFirst = starts.reversed();

        // when
        var upcoming = requestUpcoming(customer);
        clock.set(Instant.parse("2026-06-03T02:00:00Z"));
        var customerNextDay = signedIn(signInCustomer(phoneNumber));
        var firstPage = customerNextDay.get().uri(PAST).exchange();
        var secondPage = requestPast(customerNextDay, 1);
        var pageAfterTheLast = requestPast(customerNextDay, 2);

        // then
        expectStartsAt(upcoming, "$", starts.toArray(String[]::new));
        firstPage
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.page")
                .isEqualTo(0)
                .jsonPath("$.totalPages")
                .isEqualTo(2);
        expectStartsAt(firstPage, "$.appointments", latestFirst.subList(0, 20).toArray(String[]::new));
        expectStartsAt(secondPage, "$.appointments", "2026-06-02T08:30", "2026-06-02T08:00");
        expectStartsAt(pageAfterTheLast, "$.appointments");
    }

    @Test
    void listed_appointment_shows_the_current_names_of_its_pet_clinic_and_service_category() {
        // given
        var admin = asFirstAdmin();
        var category = createServiceCategory(admin, uniqueServiceCategoryName());
        var clinic = createClinic(admin, uniqueClinicName());
        var opened = setOpeningHours(admin, clinic.id(), clinic.version(), TUESDAY_MORNING);
        var version = setSlotCapacities(admin, clinic.id(), opened, List.of(capacityOf(category.id(), 1)));
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));
        var appointmentId = bookAppointment(customer, petId, clinic.id(), category.id(), "2026-06-02T08:00");
        var newClinicName = uniqueClinicName();
        var newCategoryName = uniqueServiceCategoryName();

        // when
        requestEditPet(
                        customer,
                        petId,
                        Map.of("name", "Vàng Anh", "species", "DOG", "version", versionOf(customer, petId)))
                .expectStatus()
                .isOk();
        requestEditClinic(admin, clinic.id(), newClinicName, version)
                .expectStatus()
                .isOk();
        requestRenameServiceCategory(admin, category.id(), newCategoryName, category.version())
                .expectStatus()
                .isOk();

        // then
        requestUpcoming(customer)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(1)
                .jsonPath("$[0].id")
                .isEqualTo(appointmentId.toString())
                .jsonPath("$[0].state")
                .isEqualTo("BOOKED")
                .jsonPath("$[0].petName")
                .isEqualTo("Vàng Anh")
                .jsonPath("$[0].clinicName")
                .isEqualTo(newClinicName)
                .jsonPath("$[0].serviceCategoryName")
                .isEqualTo(newCategoryName);
    }

    @Test
    void appointment_stays_booked_when_an_admin_closes_the_clinic_or_lowers_its_slot_capacity_later() {
        // given
        var admin = asFirstAdmin();
        var grooming = createUniqueServiceCategory();
        var clinic = createClinic(admin, uniqueClinicName());
        var opened = setOpeningHours(admin, clinic.id(), clinic.version(), TUESDAY_MORNING);
        var version = setSlotCapacities(admin, clinic.id(), opened, List.of(capacityOf(grooming, 1)));
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));
        requestBookAppointment(
                        customer,
                        Map.of(
                                "petId",
                                petId,
                                "clinicId",
                                clinic.id(),
                                "serviceCategoryId",
                                grooming,
                                "startsAt",
                                "2026-06-02T08:00",
                                "note",
                                "Sợ kim tiêm"))
                .expectStatus()
                .isCreated();

        // when
        addClosureDay(admin, clinic.id(), "2026-06-02");
        var shortened = setOpeningHours(admin, clinic.id(), version, List.of(openOn("TUESDAY", "08:30", "09:00")));
        setSlotCapacities(admin, clinic.id(), shortened, List.of(capacityOf(grooming, 0)));

        // then
        requestUpcoming(customer)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[0].startsAt")
                .isEqualTo("2026-06-02T08:00")
                .jsonPath("$[0].state")
                .isEqualTo("BOOKED")
                .jsonPath("$[0].note")
                .isEqualTo("Sợ kim tiêm");
    }

    @Test
    void customer_sees_only_their_own_appointments() {
        // given
        var grooming = createUniqueServiceCategory();
        var clinicId = createBookableClinic(asFirstAdmin(), grooming, 2, TUESDAY_MORNING);
        var another = signedInAs("CUSTOMER");
        bookAppointment(another, addOwnPet(another, dog("Vàng")), clinicId, grooming, "2026-06-02T08:00");
        var phoneNumber = uniquePhoneNumber();

        // when
        var upcoming = requestUpcoming(signedIn(signInCustomer(phoneNumber)));
        clock.set(Instant.parse("2026-06-03T02:00:00Z"));
        var past = requestPast(signedIn(signInCustomer(phoneNumber)), 0);

        // then
        expectStartsAt(upcoming, "$");
        expectStartsAt(past, "$.appointments");
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "2147483647", "first"})
    void page_that_does_not_exist_for_any_customer_is_refused(String page) {
        // given
        var customer = signedInAs("CUSTOMER");

        // when
        var response = customer.get().uri(PAST + "?page={page}", page).exchange();

        // then
        expectRefused(response, 400, "invalid-request");
    }

    @Test
    void staff_have_no_appointments_of_their_own() {
        // given
        var staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var upcoming = requestUpcoming(staffMember);
        var past = requestPast(staffMember, 0);

        // then
        expectForbidden(upcoming);
        expectForbidden(past);
    }

    private static ResponseSpec requestUpcoming(RestTestClient customer) {
        return customer.get().uri(UPCOMING).exchange();
    }

    private static ResponseSpec requestPast(RestTestClient customer, int page) {
        return customer.get().uri(PAST + "?page={page}", page).exchange();
    }

    /** Fails the test unless the list at this path holds exactly the Appointments with these starts, in this order. */
    private static void expectStartsAt(ResponseSpec response, String listPath, String... starts) {
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath(listPath + "[*].startsAt")
                .isEqualTo(List.of(starts));
    }
}
