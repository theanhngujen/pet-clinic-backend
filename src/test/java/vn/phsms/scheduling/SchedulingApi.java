package vn.phsms.scheduling;

import static vn.phsms.clinics.ClinicsApi.capacityOf;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.setOpeningHours;
import static vn.phsms.clinics.ClinicsApi.setSlotCapacities;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/** Requests to the scheduling endpoints that several tests share. */
final class SchedulingApi {

    static final String TIME_SLOTS = "/api/v1/clinics/{id}/time-slots?date={date}&serviceCategoryId={categoryId}";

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
}
