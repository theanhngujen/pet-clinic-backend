package vn.phsms.scheduling;

import static org.awaitility.Awaitility.await;
import static vn.phsms.clinics.ClinicsApi.capacityOf;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.openOn;
import static vn.phsms.clinics.ClinicsApi.setOpeningHours;
import static vn.phsms.clinics.ClinicsApi.setSlotCapacities;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/** Requests to the scheduling endpoints that several tests share, also those of other modules. */
public final class SchedulingApi {

    static final String TIME_SLOTS = "/api/v1/clinics/{id}/time-slots?date={date}&serviceCategoryId={categoryId}";
    static final String OWN_APPOINTMENTS = "/api/v1/customers/me/appointments";
    static final String APPOINTMENT = "/api/v1/appointments/{id}";
    public static final String CLINIC_APPOINTMENTS = "/api/v1/clinics/{id}/appointments";

    /** Opening Hours with two Time Slots, at 08:00 and 08:30, every Tuesday. */
    public static final List<Map<String, String>> TUESDAY_MORNING = List.of(openOn("TUESDAY", "08:00", "09:00"));

    private SchedulingApi() {}

    /** Creates a Clinic with these Opening Hours and this Slot Capacity for one Service Category. */
    public static UUID createBookableClinic(
            RestTestClient admin, UUID serviceCategoryId, int capacity, List<Map<String, String>> openingHours) {
        return createBookableClinic(admin, uniqueClinicName(), serviceCategoryId, capacity, openingHours);
    }

    /** Creates a Clinic with this name, these Opening Hours and this Slot Capacity for one Service Category. */
    public static UUID createBookableClinic(
            RestTestClient admin,
            String clinicName,
            UUID serviceCategoryId,
            int capacity,
            List<Map<String, String>> openingHours) {
        var clinic = createClinic(admin, clinicName);
        var version = setOpeningHours(admin, clinic.id(), clinic.version(), openingHours);
        setSlotCapacities(admin, clinic.id(), version, List.of(capacityOf(serviceCategoryId, capacity)));
        return clinic.id();
    }

    public static ResponseSpec requestTimeSlots(
            RestTestClient client, UUID clinicId, String date, UUID serviceCategoryId) {
        return client.get().uri(TIME_SLOTS, clinicId, date, serviceCategoryId).exchange();
    }

    /** Books an Appointment without a note as the signed-in Customer; {@code startsAt} is local time in Vietnam. */
    public static ResponseSpec requestBookAppointment(
            RestTestClient customer, UUID petId, UUID clinicId, UUID serviceCategoryId, String startsAt) {
        return requestBookAppointment(
                customer,
                Map.of(
                        "petId", petId,
                        "clinicId", clinicId,
                        "serviceCategoryId", serviceCategoryId,
                        "startsAt", startsAt));
    }

    static ResponseSpec requestBookAppointment(RestTestClient customer, Map<String, Object> appointment) {
        return customer.post()
                .uri(OWN_APPOINTMENTS)
                .contentType(MediaType.APPLICATION_JSON)
                .body(appointment)
                .exchange();
    }

    /** Books an Appointment and returns its id, failing the test if it is refused. */
    public static UUID bookAppointment(
            RestTestClient customer, UUID petId, UUID clinicId, UUID serviceCategoryId, String startsAt) {
        return requestBookAppointment(customer, petId, clinicId, serviceCategoryId, startsAt)
                .expectStatus()
                .isCreated()
                .returnResult(Identified.class)
                .getResponseBody()
                .id();
    }

    /** Books an Appointment without a note as the signed-in Customer Service Staff member, at this Clinic. */
    public static ResponseSpec requestBookAtFrontDesk(
            RestTestClient staffMember, UUID clinicId, UUID petId, UUID serviceCategoryId, String startsAt) {
        return requestBookAtFrontDesk(
                staffMember,
                clinicId,
                Map.of("petId", petId, "serviceCategoryId", serviceCategoryId, "startsAt", startsAt));
    }

    static ResponseSpec requestBookAtFrontDesk(
            RestTestClient staffMember, UUID clinicId, Map<String, Object> appointment) {
        return staffMember
                .post()
                .uri(CLINIC_APPOINTMENTS, clinicId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(appointment)
                .exchange();
    }

    /** Books an Appointment at the front desk and returns its id, failing the test if it is refused. */
    public static UUID bookAtFrontDesk(
            RestTestClient staffMember, UUID clinicId, UUID petId, UUID serviceCategoryId, String startsAt) {
        return requestBookAtFrontDesk(staffMember, clinicId, petId, serviceCategoryId, startsAt)
                .expectStatus()
                .isCreated()
                .returnResult(Identified.class)
                .getResponseBody()
                .id();
    }

    /** Reads the Appointments of a Clinic for this date, grouped by Time Slot. */
    public static ResponseSpec requestDailySchedule(RestTestClient staffMember, UUID clinicId, String date) {
        return staffMember
                .get()
                .uri(CLINIC_APPOINTMENTS + "?date={date}", clinicId, date)
                .exchange();
    }

    /** Waits until the daily schedule shows the Appointment in this state, failing the test if it never does. */
    static void awaitAppointmentState(
            RestTestClient staffMember, UUID clinicId, String date, UUID appointmentId, String state) {
        await().untilAsserted(() -> expectAppointmentState(staffMember, clinicId, date, appointmentId, state));
    }

    /** Fails the test unless the daily schedule shows the Appointment in this state. */
    static void expectAppointmentState(
            RestTestClient staffMember, UUID clinicId, String date, UUID appointmentId, String state) {
        requestDailySchedule(staffMember, clinicId, date)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[*].appointments[?(@.id == '" + appointmentId + "')].state")
                .isEqualTo(List.of(state));
    }

    /** Cancels an Appointment for this reason as the signed-in Customer Service Staff member. */
    static ResponseSpec requestCancelAppointment(RestTestClient staffMember, UUID appointmentId, String reason) {
        return requestCancelAppointment(staffMember, appointmentId, Map.of("reason", reason));
    }

    static ResponseSpec requestCancelAppointment(
            RestTestClient staffMember, UUID appointmentId, Map<String, String> cancellation) {
        return staffMember
                .post()
                .uri(APPOINTMENT + "/cancel", appointmentId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(cancellation)
                .exchange();
    }

    /** Checks in an Appointment and assigns this Veterinarian to the Visit it starts. */
    static ResponseSpec requestCheckIn(RestTestClient staffMember, UUID appointmentId, UUID veterinarianId) {
        return requestCheckIn(staffMember, appointmentId, Map.of("veterinarianId", veterinarianId));
    }

    static ResponseSpec requestCheckIn(RestTestClient staffMember, UUID appointmentId, Map<String, Object> checkIn) {
        return staffMember
                .post()
                .uri(APPOINTMENT + "/check-in", appointmentId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(checkIn)
                .exchange();
    }

    /** Checks in an Appointment and returns the id of the Visit it starts, failing the test if it is refused. */
    public static UUID checkIn(RestTestClient staffMember, UUID appointmentId, UUID veterinarianId) {
        return requestCheckIn(staffMember, appointmentId, veterinarianId)
                .expectStatus()
                .isOk()
                .returnResult(StartedVisit.class)
                .getResponseBody()
                .visitId();
    }

    /** Checks in and returns the state of the Appointment, or the error code when it is refused. */
    static String checkInStateOrCode(RestTestClient staffMember, UUID appointmentId, UUID veterinarianId) {
        var answer = requestCheckIn(staffMember, appointmentId, veterinarianId)
                .returnResult(CheckInAnswer.class)
                .getResponseBody();
        return answer.appointment() == null
                ? answer.code()
                : answer.appointment().state();
    }

    /** The state of the Appointment a response carries, or the error code when the request was refused. */
    static String stateOrCodeOf(ResponseSpec response) {
        var answer = response.returnResult(StateOrCode.class).getResponseBody();
        return answer.code() == null ? answer.state() : answer.code();
    }

    /** Fails the test unless the 08:00 and 08:30 Time Slots of Tuesday 2 June 2026 have these remaining capacities. */
    public static void expectRemainingCapacities(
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

    /** Cancels an Appointment as the signed-in Customer. */
    public static ResponseSpec requestCancelOwnAppointment(RestTestClient customer, UUID appointmentId) {
        return customer.post()
                .uri(OWN_APPOINTMENTS + "/{id}/cancel", appointmentId)
                .exchange();
    }

    /** The state of an Appointment, or the error code of a refusal. */
    private record StateOrCode(String state, String code) {}

    /** The id of the Visit a check-in started. */
    private record StartedVisit(UUID visitId) {}

    /** The Appointment a check-in answers, or the error code of a refusal. */
    private record CheckInAnswer(CheckedIn appointment, String code) {}

    private record CheckedIn(String state) {}

    /** The id of an Appointment. */
    private record Identified(UUID id) {}
}
