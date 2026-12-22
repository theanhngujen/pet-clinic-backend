package vn.phsms.notifications;

import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.scheduling.SchedulingApi.TUESDAY_MORNING;
import static vn.phsms.scheduling.SchedulingApi.bookAppointment;
import static vn.phsms.scheduling.SchedulingApi.createBookableClinic;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/**
 * Base for tests that start at 09:00 in Vietnam on Monday 1 June 2026 with a Booked Appointment for the dog Vàng of a
 * signed-in Customer, on Tuesday 2 June at 08:00. The Customer has registered no device yet.
 */
abstract class WithBookedAppointment extends ApiTest {

    /** 19:00 in Vietnam on the evening before the Appointment. */
    protected static final Instant EVENING_BEFORE = Instant.parse("2026-06-01T12:00:00Z");

    protected String clinicName;
    protected UUID clinicId;
    protected UUID grooming;
    protected String phoneNumber;
    protected RestTestClient customer;
    protected UUID petId;
    protected UUID appointmentId;

    @BeforeEach
    void bookAppointmentForTuesdayAtEight() {
        grooming = createUniqueServiceCategory();
        clinicName = uniqueClinicName();
        clinicId = createBookableClinic(asFirstAdmin(), clinicName, grooming, 5, TUESDAY_MORNING);
        phoneNumber = uniquePhoneNumber();
        customer = signedIn(signInCustomer(phoneNumber));
        petId = addOwnPet(customer, dog("Vàng"));
        appointmentId = bookAppointment(customer, petId, clinicId, grooming, "2026-06-02T08:00");
    }

    protected void remindOfAppointments() {
        runJob("AppointmentReminderJob.remind");
    }
}
