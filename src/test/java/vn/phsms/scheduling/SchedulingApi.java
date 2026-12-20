package vn.phsms.scheduling;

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
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/** Requests to the scheduling endpoints that several tests share. */
final class SchedulingApi {

    static final String TIME_SLOTS = "/api/v1/clinics/{id}/time-slots?date={date}&serviceCategoryId={categoryId}";
    static final String OWN_APPOINTMENTS = "/api/v1/customers/me/appointments";

    /** Opening Hours with two Time Slots, at 08:00 and 08:30, every Tuesday. */
    static final List<Map<String, String>> TUESDAY_MORNING = List.of(openOn("TUESDAY", "08:00", "09:00"));

    private SchedulingApi() {}

    /** Creates a Clinic with these Opening Hours and this Slot Capacity for one Service Category. */
    static UUID createBookableClinic(
            RestTestClient admin, UUID serviceCategoryId, int capacity, List<Map<String, String>> openingHours) {
        var clinic = createClinic(admin, uniqueClinicName());
        var version = setOpeningHours(admin, clinic.id(), clinic.version(), openingHours);
        setSlotCapacities(admin, clinic.id(), version, List.of(capacityOf(serviceCategoryId, capacity)));
        return clinic.id();
    }

    static ResponseSpec requestTimeSlots(RestTestClient client, UUID clinicId, String date, UUID serviceCategoryId) {
        return client.get().uri(TIME_SLOTS, clinicId, date, serviceCategoryId).exchange();
    }

    /** Books an Appointment without a note as the signed-in Customer; {@code startsAt} is local time in Vietnam. */
    static ResponseSpec requestBookAppointment(
            RestTestClient customer, UUID petId, UUID clinicId, UUID serviceCategoryId, String startsAt) {
        return requestBookAppointment(
                customer,
                Map.of(
                        "petId", petId,
                        "clinicId", clinicId,
                        "serviceCategoryId", serviceCategoryId,
                        "startsAt", startsAt));
    }

    static ResponseSpec requestBookAppointment(RestTestClient customer, Map<String, Object> booking) {
        return customer.post()
                .uri(OWN_APPOINTMENTS)
                .contentType(MediaType.APPLICATION_JSON)
                .body(booking)
                .exchange();
    }

    /** Books an Appointment and returns its id, failing the test if it is refused. */
    static UUID bookAppointment(
            RestTestClient customer, UUID petId, UUID clinicId, UUID serviceCategoryId, String startsAt) {
        return requestBookAppointment(customer, petId, clinicId, serviceCategoryId, startsAt)
                .expectStatus()
                .isCreated()
                .returnResult(Identified.class)
                .getResponseBody()
                .id();
    }

    /** Fails the test unless the request was refused with this status and error code. */
    static void expectRefused(ResponseSpec response, int status, String code) {
        response.expectStatus()
                .isEqualTo(status)
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo(code);
    }

    /** The id of an Appointment. */
    private record Identified(UUID id) {}
}
