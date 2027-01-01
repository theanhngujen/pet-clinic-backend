package com.phs.notifications;

import static com.phs.clinics.ClinicsApi.uniqueClinicName;
import static com.phs.customers.PetsApi.addOwnPet;
import static com.phs.customers.PetsApi.dog;
import static com.phs.scheduling.SchedulingApi.TUESDAY_MORNING;
import static com.phs.scheduling.SchedulingApi.bookAppointment;
import static com.phs.scheduling.SchedulingApi.createBookableClinic;

import com.phs.support.ApiTest;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.client.RestTestClient;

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
