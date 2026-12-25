package vn.phsms.clinics;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/** Requests to the Clinic endpoints that several tests share, also those of modules that build on Clinics. */
public final class ClinicsApi {

    static final String CLINICS = "/api/v1/clinics";
    static final String CLINIC = CLINICS + "/{id}";
    static final String DEACTIVATE_CLINIC = CLINIC + "/deactivate";
    static final String OPENING_HOURS = CLINIC + "/opening-hours";
    static final String CLOSURE_DAYS = CLINIC + "/closure-days";
    static final String CLOSURE_DAY = CLOSURE_DAYS + "/{date}";

    static final String SLOT_CAPACITIES = CLINIC + "/slot-capacities";

    private ClinicsApi() {}

    /** A uniquely named Clinic, since the test database is shared and never reset. */
    public static String uniqueClinicName() {
        return "Clinic " + UUID.randomUUID();
    }

    public static ResponseSpec requestCreateClinic(RestTestClient client, String name) {
        return client.post()
                .uri(CLINICS)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", name, "address", "1 Tran Hung Dao, Hoan Kiem, Ha Noi", "phone", "024 3825 0000"))
                .exchange();
    }

    /** Creates a Clinic, failing the test if it is refused. */
    public static CreatedClinic createClinic(RestTestClient admin, String name) {
        return requestCreateClinic(admin, name)
                .expectStatus()
                .isCreated()
                .returnResult(CreatedClinic.class)
                .getResponseBody();
    }

    /** Gives the Clinic this name; its address and phone stay as {@link #requestCreateClinic} set them. */
    public static ResponseSpec requestEditClinic(RestTestClient client, UUID clinicId, String name, long version) {
        return requestEditClinic(
                client,
                clinicId,
                Map.of(
                        "name",
                        name,
                        "address",
                        "1 Tran Hung Dao, Hoan Kiem, Ha Noi",
                        "phone",
                        "024 3825 0000",
                        "version",
                        version));
    }

    public static ResponseSpec requestEditClinic(RestTestClient client, UUID clinicId, Map<String, Object> edit) {
        return client.put()
                .uri(CLINIC, clinicId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(edit)
                .exchange();
    }

    public static ResponseSpec requestDeactivateClinic(RestTestClient client, UUID clinicId) {
        return client.post().uri(DEACTIVATE_CLINIC, clinicId).exchange();
    }

    /** Hours of one day of the week, such as {@code openOn("MONDAY", "08:00", "17:30")}. */
    public static Map<String, String> openOn(String dayOfWeek, String opensAt, String closesAt) {
        return Map.of("dayOfWeek", dayOfWeek, "opensAt", opensAt, "closesAt", closesAt);
    }

    /** Sets the Opening Hours of a Clinic to the given days; every other day of the week is closed. */
    static ResponseSpec requestSetOpeningHours(
            RestTestClient client, UUID clinicId, long version, List<Map<String, String>> days) {
        return client.put()
                .uri(OPENING_HOURS, clinicId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("days", days, "version", version))
                .exchange();
    }

    /** Sets the Opening Hours of a Clinic and returns its new version, failing the test if they are refused. */
    public static long setOpeningHours(
            RestTestClient admin, UUID clinicId, long version, List<Map<String, String>> days) {
        return requestSetOpeningHours(admin, clinicId, version, days)
                .expectStatus()
                .isOk()
                .returnResult(Versioned.class)
                .getResponseBody()
                .version();
    }

    public static ResponseSpec requestAddClosureDay(RestTestClient client, UUID clinicId, String date) {
        return client.post()
                .uri(CLOSURE_DAYS, clinicId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("date", date))
                .exchange();
    }

    /** Adds a Closure Day to a Clinic, failing the test if it is refused. */
    public static void addClosureDay(RestTestClient admin, UUID clinicId, String date) {
        requestAddClosureDay(admin, clinicId, date).expectStatus().isCreated();
    }

    public static ResponseSpec requestRemoveClosureDay(RestTestClient client, UUID clinicId, String date) {
        return client.delete().uri(CLOSURE_DAY, clinicId, date).exchange();
    }

    /** The Slot Capacity of one Service Category, such as {@code capacityOf(grooming, 2)}. */
    public static Map<String, Object> capacityOf(UUID serviceCategoryId, int capacity) {
        return Map.of("serviceCategoryId", serviceCategoryId, "capacity", capacity);
    }

    /** Sets the Slot Capacity of the given Service Categories at a Clinic; every other one cannot be booked there. */
    static ResponseSpec requestSetSlotCapacities(
            RestTestClient client, UUID clinicId, long version, List<Map<String, Object>> slotCapacities) {
        return client.put()
                .uri(SLOT_CAPACITIES, clinicId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("slotCapacities", slotCapacities, "version", version))
                .exchange();
    }

    /** Sets the Slot Capacities of a Clinic and returns its new version, failing the test if they are refused. */
    public static long setSlotCapacities(
            RestTestClient admin, UUID clinicId, long version, List<Map<String, Object>> slotCapacities) {
        return requestSetSlotCapacities(admin, clinicId, version, slotCapacities)
                .expectStatus()
                .isOk()
                .returnResult(Versioned.class)
                .getResponseBody()
                .version();
    }

    /** Fails the test unless the Clinic has this Slot Capacity for the Service Category. */
    static void expectSlotCapacity(RestTestClient staff, UUID clinicId, UUID serviceCategoryId, int capacity) {
        staff.get()
                .uri(SLOT_CAPACITIES, clinicId)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.slotCapacities[?(@.serviceCategoryId == '" + serviceCategoryId + "')].capacity")
                .isEqualTo(List.of(capacity));
    }

    /** The parts of a Clinic the tests need. */
    public record CreatedClinic(UUID id, long version) {}

    /** The version of a Clinic a response carries. */
    private record Versioned(long version) {}
}
