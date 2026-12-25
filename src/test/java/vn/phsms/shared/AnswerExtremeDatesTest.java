package vn.phsms.shared;

import static java.util.stream.Collectors.toSet;
import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.billing.BillingApi.requestInvoicesOnDate;
import static vn.phsms.catalog.CatalogApi.chooseServiceOfHealthCertificates;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.createServiceCategory;
import static vn.phsms.catalog.CatalogApi.createVaccine;
import static vn.phsms.catalog.CatalogApi.fixedPriceService;
import static vn.phsms.catalog.CatalogApi.uniqueServiceCategoryName;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.catalog.CatalogApi.uniqueVaccineName;
import static vn.phsms.catalog.CatalogApi.vaccine;
import static vn.phsms.clinics.ClinicsApi.addClosureDay;
import static vn.phsms.clinics.ClinicsApi.capacityOf;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.openOn;
import static vn.phsms.clinics.ClinicsApi.requestAddClosureDay;
import static vn.phsms.clinics.ClinicsApi.requestRemoveClosureDay;
import static vn.phsms.clinics.ClinicsApi.setOpeningHours;
import static vn.phsms.clinics.ClinicsApi.setSlotCapacities;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;
import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.CustomersApi.currentCustomerId;
import static vn.phsms.customers.CustomersApi.editCustomer;
import static vn.phsms.customers.MicrochipsApi.requestRecordMicrochip;
import static vn.phsms.customers.MicrochipsApi.uniqueMicrochipNumber;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestAddOwnPet;
import static vn.phsms.customers.PetsApi.requestAddPetOfCustomer;
import static vn.phsms.customers.PetsApi.requestEditPet;
import static vn.phsms.customers.PetsApi.versionOf;
import static vn.phsms.reporting.ReportsApi.requestNextDueDates;
import static vn.phsms.reporting.ReportsApi.requestRevenue;
import static vn.phsms.reporting.ReportsApi.requestVisitCounts;
import static vn.phsms.scheduling.SchedulingApi.requestBookAppointment;
import static vn.phsms.scheduling.SchedulingApi.requestBookAtFrontDesk;
import static vn.phsms.scheduling.SchedulingApi.requestDailySchedule;
import static vn.phsms.scheduling.SchedulingApi.requestTimeSlots;
import static vn.phsms.support.StoredPhotos.photoOf;
import static vn.phsms.visits.VisitsApi.anesthesiaConsent;
import static vn.phsms.visits.VisitsApi.healthCertificate;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestIssueHealthCertificate;
import static vn.phsms.visits.VisitsApi.requestRecordAnesthesiaConsent;
import static vn.phsms.visits.VisitsApi.requestVaccinate;
import static vn.phsms.visits.VisitsApi.requestVisitsOnDate;
import static vn.phsms.visits.VisitsApi.startVisit;
import static vn.phsms.visits.VisitsApi.uploadConsentPhoto;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.phsms.support.ApiTest;

/**
 * Java holds dates far beyond the ones PostgreSQL can store, so an endpoint that hands such a date to the database
 * fails. An endpoint that starts taking a date must be added to {@link #requestsTakingADate}.
 */
class AnswerExtremeDatesTest extends ApiTest {

    /** How the API documentation names a date, an instant, and a local date and time. */
    private static final Set<String> DATE_FORMATS = Set.of("date", "date-time", "date-time-local");

    @Test
    void every_endpoint_that_takes_a_date_is_checked_with_a_request_that_works() throws Exception {
        // given
        var requests = requestsTakingADate();

        // when
        var documented = documentedEndpointsTakingADate();

        // then
        assertThat(requests.stream().map(DateRequest::endpoint).collect(toSet()))
                .isEqualTo(documented);
        var softly = new SoftAssertions();
        for (var request : requests) {
            softly.assertThat(statusOf(request, request.acceptedDate()))
                    .as(request.endpoint())
                    .isBetween(200, 299);
        }
        softly.assertAll();
    }

    @ParameterizedTest
    @ValueSource(strings = {"0000-01-01", "9999-12-31", "+300000-01-01", "+999999999-12-31", "-999999999-01-01"})
    void extreme_date_never_makes_an_endpoint_fail(String date) throws Exception {
        // given
        var requests = requestsTakingADate();

        // when
        var softly = new SoftAssertions();
        for (var request : requests) {
            // then
            softly.assertThat(statusOf(request, date)).as(request.endpoint()).isLessThan(500);
        }
        softly.assertAll();
    }

    /** One request for every endpoint that takes a date or a date with a time, with all its other values valid. */
    private List<DateRequest> requestsTakingADate() throws Exception {
        var admin = asFirstAdmin();
        var serviceCategoryId =
                createServiceCategory(admin, uniqueServiceCategoryName()).id();
        var clinic = createClinic(admin, uniqueClinicName());
        var version =
                setOpeningHours(admin, clinic.id(), clinic.version(), List.of(openOn("TUESDAY", "08:00", "09:00")));
        setSlotCapacities(admin, clinic.id(), version, List.of(capacityOf(serviceCategoryId, 1)));
        addClosureDay(admin, clinic.id(), "2026-06-03");
        var customer = signedInAs("CUSTOMER");
        var petId = addOwnPet(customer, dog("Vàng"));
        var petVersion = versionOf(customer, petId);
        var newVeterinarian = createStaffMember("VETERINARIAN", clinic.id());
        var veterinarian = signedIn(signIn(newVeterinarian.username(), newVeterinarian.password()));
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinic.id());
        var visitId = startVisit(customerServiceStaff, clinic.id(), petId, newVeterinarian.id());
        var serviceId = createService(admin, fixedPriceService(serviceCategoryId, uniqueServiceName(), 250_000))
                .id();
        var vaccineId = createVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 21, serviceId))
                .id();
        // A Health Certificate needs the name of the Customer, the weight, and the Service it is billed as.
        editCustomer(customerServiceStaff, currentCustomerId(customer), "Nguyễn Thị Hoa", "");
        recordWeight(customerServiceStaff, visitId, 12.5);
        chooseServiceOfHealthCertificates(admin, serviceId);
        var consentPhotoId = uploadConsentPhoto(veterinarian, visitId, photoOf("the signed paper"));
        return List.of(
                new DateRequest(
                        "GET /api/v1/clinics/{id}/time-slots",
                        "2026-06-02",
                        date -> requestTimeSlots(customer, clinic.id(), date, serviceCategoryId)),
                new DateRequest(
                        "POST /api/v1/clinics/{id}/closure-days",
                        "2026-06-04",
                        date -> requestAddClosureDay(admin, clinic.id(), date)),
                new DateRequest(
                        "DELETE /api/v1/clinics/{id}/closure-days/{date}",
                        "2026-06-03",
                        date -> requestRemoveClosureDay(admin, clinic.id(), date)),
                new DateRequest(
                        "POST /api/v1/customers/me/pets",
                        "2023-04-15",
                        date -> requestAddOwnPet(customer, petBornOn(date))),
                new DateRequest("POST /api/v1/customers/{customerId}/pets", "2023-04-15", date -> {
                    var staff = signedInAs("CUSTOMER_SERVICE_STAFF");
                    var customerId = createCustomer(staff, "Nguyễn An", uniquePhoneNumber());
                    return requestAddPetOfCustomer(staff, customerId, petBornOn(date));
                }),
                new DateRequest(
                        "PUT /api/v1/pets/{id}",
                        "2023-04-15",
                        date -> requestEditPet(
                                customer,
                                petId,
                                Map.of("name", "Vàng", "species", "DOG", "dateOfBirth", date, "version", petVersion))),
                new DateRequest(
                        "POST /api/v1/pets/{id}/microchip",
                        "2024-03-09",
                        date -> requestRecordMicrochip(
                                veterinarian, petId, Map.of("number", uniqueMicrochipNumber(), "implantedOn", date))),
                new DateRequest(
                        "POST /api/v1/customers/me/appointments",
                        "2026-06-02",
                        date -> requestBookAppointment(
                                customer, petId, clinic.id(), serviceCategoryId, date + "T08:30")),
                new DateRequest(
                        "POST /api/v1/clinics/{id}/appointments",
                        "2026-06-02",
                        date -> requestBookAtFrontDesk(
                                asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinic.id()),
                                clinic.id(),
                                petId,
                                serviceCategoryId,
                                date + "T08:00")),
                new DateRequest(
                        "GET /api/v1/clinics/{id}/appointments",
                        "2026-06-02",
                        date -> requestDailySchedule(asNewStaffMember("VETERINARIAN", clinic.id()), clinic.id(), date)),
                new DateRequest(
                        "GET /api/v1/clinics/{id}/visits",
                        "2026-06-01",
                        date -> requestVisitsOnDate(admin, clinic.id(), date)),
                new DateRequest(
                        "GET /api/v1/clinics/{id}/invoices",
                        "2026-06-01",
                        date -> requestInvoicesOnDate(admin, clinic.id(), date)),
                new DateRequest(
                        "POST /api/v1/visits/{id}/vaccinations",
                        "2026-06-22",
                        date -> requestVaccinate(
                                veterinarian, visitId, Map.of("vaccineId", vaccineId, "nextDueDate", date))),
                new DateRequest(
                        "POST /api/v1/visits/{id}/health-certificates",
                        "2026-06-11",
                        date -> requestIssueHealthCertificate(veterinarian, visitId, healthCertificate(date))),
                new DateRequest(
                        "POST /api/v1/visits/{id}/anesthesia-consents",
                        "2026-06-01",
                        date -> requestRecordAnesthesiaConsent(
                                veterinarian,
                                visitId,
                                anesthesiaConsent("Nguyễn Thị Hoa", date + "T08:45", consentPhotoId))),
                new DateRequest(
                        "GET /api/v1/reports/revenue", "2026-06-01", date -> requestRevenue(admin, "DAY", date, date)),
                new DateRequest(
                        "GET /api/v1/reports/visits", "2026-06-01", date -> requestVisitCounts(admin, date, date)),
                new DateRequest(
                        "GET /api/v1/reports/next-due-dates", "2026-06-01", date -> requestNextDueDates(admin, date)));
    }

    private static Map<String, Object> petBornOn(String date) {
        return Map.of("name", "Vàng", "species", "DOG", "dateOfBirth", date);
    }

    private static int statusOf(DateRequest request, String date) {
        return request.send().apply(date).returnResult().getStatus().value();
    }

    /** The endpoints of the API, such as {@code GET /api/v1/clinics}, with a date in their parameters or body. */
    private Set<String> documentedEndpointsTakingADate() {
        var documentation = JsonMapper.shared()
                .readTree(api.get()
                        .uri("/v3/api-docs")
                        .exchange()
                        .expectStatus()
                        .isOk()
                        .returnResult(String.class)
                        .getResponseBody());
        var endpoints = new TreeSet<String>();
        for (var path : documentation.get("paths").properties()) {
            if (!path.getKey().startsWith("/api/v1/")) {
                continue;
            }
            for (var operation : path.getValue().properties()) {
                var seen = new HashSet<String>();
                if (hasDate(operation.getValue().path("parameters"), documentation, seen)
                        || hasDate(operation.getValue().path("requestBody"), documentation, seen)) {
                    endpoints.add(operation.getKey().toUpperCase(Locale.ROOT) + " " + path.getKey());
                }
            }
        }
        return endpoints;
    }

    /** Whether a date or a date with a time is described anywhere in this part, or in a schema it refers to. */
    private static boolean hasDate(JsonNode part, JsonNode documentation, Set<String> seenReferences) {
        if (DATE_FORMATS.contains(part.path("format").asString(""))) {
            return true;
        }
        var reference = part.path("$ref").asString("");
        if (!reference.isEmpty()
                && seenReferences.add(reference)
                && hasDate(documentation.at(reference.substring("#".length())), documentation, seenReferences)) {
            return true;
        }
        for (var child : part) {
            if (hasDate(child, documentation, seenReferences)) {
                return true;
            }
        }
        return false;
    }

    /** A request for one endpoint that answers 2xx for {@code acceptedDate}. */
    private record DateRequest(String endpoint, String acceptedDate, Function<String, ResponseSpec> send) {}
}
