package vn.phsms.catalog;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/** Requests to the catalog endpoints that several tests share, also those of modules that build on the catalog. */
public final class CatalogApi {

    static final String SERVICE_CATEGORIES = "/api/v1/service-categories";
    static final String SERVICE_CATEGORY = SERVICE_CATEGORIES + "/{id}";

    static final String DEACTIVATE_SERVICE_CATEGORY = SERVICE_CATEGORY + "/deactivate";

    public static final String SERVICES = "/api/v1/services";
    public static final String SERVICE = SERVICES + "/{id}";
    public static final String DEACTIVATE_SERVICE = SERVICE + "/deactivate";

    public static final String MEDICINES = "/api/v1/medicines";
    public static final String MEDICINE = MEDICINES + "/{id}";
    public static final String DEACTIVATE_MEDICINE = MEDICINE + "/deactivate";

    public static final String VACCINES = "/api/v1/vaccines";
    public static final String VACCINE = VACCINES + "/{id}";
    public static final String DEACTIVATE_VACCINE = VACCINE + "/deactivate";

    static final String MICROCHIP_IMPLANT_BILLING = "/api/v1/automatic-billing/microchip-implants";
    static final String HEALTH_CERTIFICATE_BILLING = "/api/v1/automatic-billing/health-certificates";

    private CatalogApi() {}

    /** A uniquely named Service, since the test database is shared and never reset. */
    public static String uniqueServiceName() {
        return "Service " + UUID.randomUUID();
    }

    /** The body of a request for a Service with a fixed price that requires no anesthesia. */
    public static Map<String, Object> fixedPriceService(UUID serviceCategoryId, String name, long price) {
        return Map.of(
                "serviceCategoryId", serviceCategoryId, "name", name, "price", price, "requiresAnesthesia", false);
    }

    /** The body of the same request for a Service, but one that requires anesthesia. */
    public static Map<String, Object> requiringAnesthesia(Map<String, Object> service) {
        var requiring = new HashMap<>(service);
        requiring.put("requiresAnesthesia", true);
        return requiring;
    }

    /** The body of a request for a Service priced by these Weight Tiers that requires no anesthesia. */
    public static Map<String, Object> weightTieredService(
            UUID serviceCategoryId, String name, List<Map<String, Object>> weightTiers) {
        return Map.of(
                "serviceCategoryId",
                serviceCategoryId,
                "name",
                name,
                "weightTiers",
                weightTiers,
                "requiresAnesthesia",
                false);
    }

    /** A Weight Tier from {@code minWeightKg} up to, but not including, {@code maxWeightKg}. */
    public static Map<String, Object> weightTier(String minWeightKg, String maxWeightKg, long price) {
        return Map.of(
                "minWeightKg", new BigDecimal(minWeightKg), "maxWeightKg", new BigDecimal(maxWeightKg), "price", price);
    }

    /** A Weight Tier for every weight from {@code minWeightKg} up. */
    public static Map<String, Object> weightTierFrom(String minWeightKg, long price) {
        return Map.of("minWeightKg", new BigDecimal(minWeightKg), "price", price);
    }

    static ResponseSpec requestCreateService(RestTestClient client, Map<String, Object> service) {
        return client.post()
                .uri(SERVICES)
                .contentType(MediaType.APPLICATION_JSON)
                .body(service)
                .exchange();
    }

    /** Creates a Service, failing the test if it is refused. */
    public static Created createService(RestTestClient admin, Map<String, Object> service) {
        return requestCreateService(admin, service)
                .expectStatus()
                .isCreated()
                .returnResult(Created.class)
                .getResponseBody();
    }

    /** Creates a uniquely named Service that requires anesthesia and returns its id, failing the test if refused. */
    public static UUID createServiceRequiringAnesthesia(RestTestClient admin, UUID serviceCategoryId) {
        return createService(
                        admin, requiringAnesthesia(fixedPriceService(serviceCategoryId, uniqueServiceName(), 900_000)))
                .id();
    }

    /** A uniquely named Medicine, since the test database is shared and never reset. */
    public static String uniqueMedicineName() {
        return "Medicine " + UUID.randomUUID();
    }

    /** The body of a request for a Medicine at this price per unit. */
    public static Map<String, Object> medicine(String name, long price) {
        return Map.of("name", name, "price", price);
    }

    static ResponseSpec requestCreateMedicine(RestTestClient client, Map<String, Object> medicine) {
        return client.post()
                .uri(MEDICINES)
                .contentType(MediaType.APPLICATION_JSON)
                .body(medicine)
                .exchange();
    }

    /** Creates a Medicine, failing the test if it is refused. */
    public static Created createMedicine(RestTestClient admin, Map<String, Object> medicine) {
        return requestCreateMedicine(admin, medicine)
                .expectStatus()
                .isCreated()
                .returnResult(Created.class)
                .getResponseBody();
    }

    /** A uniquely named Vaccine, since the test database is shared and never reset. */
    public static String uniqueVaccineName() {
        return "Vaccine " + UUID.randomUUID();
    }

    /**
     * The body of a request for a Vaccine for this species, {@code DOG} or {@code CAT}, whose Vaccinations are billed
     * as this Service.
     */
    public static Map<String, Object> vaccine(String name, String species, int nextDoseIntervalDays, UUID serviceId) {
        return Map.of(
                "name", name, "species", species, "nextDoseIntervalDays", nextDoseIntervalDays, "serviceId", serviceId);
    }

    /** The body of a request that edits a Vaccine, whose species stays the one it was created for. */
    public static Map<String, Object> vaccineEdit(String name, int nextDoseIntervalDays, UUID serviceId) {
        return Map.of("name", name, "nextDoseIntervalDays", nextDoseIntervalDays, "serviceId", serviceId);
    }

    static ResponseSpec requestCreateVaccine(RestTestClient client, Map<String, Object> vaccine) {
        return client.post()
                .uri(VACCINES)
                .contentType(MediaType.APPLICATION_JSON)
                .body(vaccine)
                .exchange();
    }

    /** Creates a Vaccine, failing the test if it is refused. */
    public static Created createVaccine(RestTestClient admin, Map<String, Object> vaccine) {
        return requestCreateVaccine(admin, vaccine)
                .expectStatus()
                .isCreated()
                .returnResult(Created.class)
                .getResponseBody();
    }

    /**
     * Edits the Service Category, Service, Medicine or Vaccine at {@code path}, such as {@link #SERVICE}, to the values
     * of {@code body}, based on the {@code version} the client last read.
     */
    public static ResponseSpec requestEdit(
            RestTestClient client, String path, UUID id, Map<String, Object> body, long version) {
        var edit = new HashMap<>(body);
        edit.put("version", version);
        return client.put()
                .uri(path, id)
                .contentType(MediaType.APPLICATION_JSON)
                .body(edit)
                .exchange();
    }

    /** Deactivates the Service, Medicine or Vaccine at {@code path}, such as {@link #DEACTIVATE_SERVICE}. */
    public static ResponseSpec requestDeactivate(RestTestClient client, String path, UUID id) {
        return client.post().uri(path, id).exchange();
    }

    /** Reads which Service a kind of record is billed as, such as {@link #MICROCHIP_IMPLANT_BILLING}. */
    static ResponseSpec requestBilledService(RestTestClient client, String billing) {
        return client.get().uri(billing).exchange();
    }

    /** The version of the choice of the Service that a kind of record is billed as, as this client reads it. */
    static long versionOfBilledService(RestTestClient staffMember, String billing) {
        return requestBilledService(staffMember, billing)
                .expectStatus()
                .isOk()
                .returnResult(Versioned.class)
                .getResponseBody()
                .version();
    }

    /**
     * Chooses the Service that a kind of record is billed as, or takes the choice back when it is null, based on the
     * {@code version} the client last read.
     */
    static ResponseSpec requestChooseBilledService(
            RestTestClient client, String billing, @Nullable UUID serviceId, long version) {
        var choice = new HashMap<String, Object>();
        choice.put("serviceId", serviceId);
        choice.put("version", version);
        return client.put()
                .uri(billing)
                .contentType(MediaType.APPLICATION_JSON)
                .body(choice)
                .exchange();
    }

    /** Bills a kind of record as this Service from now on, or as none when it is null, failing if it is refused. */
    static void chooseBilledService(RestTestClient admin, String billing, @Nullable UUID serviceId) {
        requestChooseBilledService(admin, billing, serviceId, versionOfBilledService(admin, billing))
                .expectStatus()
                .isOk();
    }

    /** Bills Microchip implants as this Service from now on, or as none when it is null, failing if it is refused. */
    public static void chooseServiceOfMicrochipImplants(RestTestClient admin, @Nullable UUID serviceId) {
        chooseBilledService(admin, MICROCHIP_IMPLANT_BILLING, serviceId);
    }

    /** Bills Health Certificates as this Service from now on, or as none when it is null, failing if it is refused. */
    public static void chooseServiceOfHealthCertificates(RestTestClient admin, @Nullable UUID serviceId) {
        chooseBilledService(admin, HEALTH_CERTIFICATE_BILLING, serviceId);
    }

    /** A uniquely named Service Category, since the test database is shared and never reset. */
    public static String uniqueServiceCategoryName() {
        return "Service Category " + UUID.randomUUID();
    }

    /** The body of a request for a Service Category that says whether only staff book it. */
    static Map<String, Object> serviceCategory(String name, boolean bookedByStaffOnly) {
        return Map.of("name", name, "bookedByStaffOnly", bookedByStaffOnly);
    }

    static ResponseSpec requestCreateServiceCategory(RestTestClient client, String name) {
        return requestCreateServiceCategory(client, Map.of("name", name));
    }

    static ResponseSpec requestCreateServiceCategory(RestTestClient client, Map<String, Object> category) {
        return client.post()
                .uri(SERVICE_CATEGORIES)
                .contentType(MediaType.APPLICATION_JSON)
                .body(category)
                .exchange();
    }

    /** Creates a Service Category that Customers book too, failing the test if it is refused. */
    public static CreatedServiceCategory createServiceCategory(RestTestClient admin, String name) {
        return createServiceCategory(admin, Map.of("name", name));
    }

    /** Creates a uniquely named Service Category that only staff book, failing the test if it is refused. */
    public static CreatedServiceCategory createServiceCategoryBookedByStaffOnly(RestTestClient admin) {
        return createServiceCategory(admin, serviceCategory(uniqueServiceCategoryName(), true));
    }

    private static CreatedServiceCategory createServiceCategory(RestTestClient admin, Map<String, Object> category) {
        return requestCreateServiceCategory(admin, category)
                .expectStatus()
                .isCreated()
                .returnResult(CreatedServiceCategory.class)
                .getResponseBody();
    }

    /** Gives a Service Category this name and leaves its booking to staff only. */
    public static ResponseSpec requestLeaveBookingToStaff(RestTestClient client, UUID id, String name, long version) {
        return requestEdit(client, SERVICE_CATEGORY, id, serviceCategory(name, true), version);
    }

    /** Gives a Service Category this name and lets Customers book it. */
    public static ResponseSpec requestRenameServiceCategory(RestTestClient client, UUID id, String name, long version) {
        return requestEdit(client, SERVICE_CATEGORY, id, serviceCategory(name, false), version);
    }

    public static ResponseSpec requestDeactivateServiceCategory(RestTestClient client, UUID id) {
        return client.post().uri(DEACTIVATE_SERVICE_CATEGORY, id).exchange();
    }

    /** The parts of a Service Category the tests need. */
    public record CreatedServiceCategory(UUID id, long version) {}

    /** The parts of a Service, Medicine or Vaccine the tests need. */
    public record Created(UUID id, long version) {}

    /** The version of the choice of the Service that a kind of record is billed as. */
    private record Versioned(long version) {}
}
