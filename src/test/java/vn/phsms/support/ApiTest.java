package vn.phsms.support;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.billing.BillingApi.awaitInvoiceOfVisit;
import static vn.phsms.billing.BillingApi.payByBankTransfer;
import static vn.phsms.billing.BillingApi.payInCash;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.createServiceCategory;
import static vn.phsms.catalog.CatalogApi.createVaccine;
import static vn.phsms.catalog.CatalogApi.fixedPriceService;
import static vn.phsms.catalog.CatalogApi.uniqueServiceCategoryName;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.catalog.CatalogApi.vaccine;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;
import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.staff.StaffApi.STAFF;
import static vn.phsms.visits.VisitsApi.addService;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.startVisit;
import static vn.phsms.visits.VisitsApi.vaccinate;
import static vn.phsms.visits.VisitsApi.writeMedicalRecord;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.scheduling.config.ScheduledTask;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import org.testcontainers.lifecycle.Startables;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.phsms.support.fakes.FakeFirebaseTokenVerifier;
import vn.phsms.support.fakes.FakePayOs;
import vn.phsms.support.fakes.FakePushSender;

/**
 * Base for every behaviour test: boots the running application against PostgreSQL and MinIO in Testcontainers and
 * drives it only over HTTP through {@link #api}. The database is initialised by the real roles script, so Flyway runs
 * as the owner role and the application connects as the app and jobs roles, exactly as in production. Every test
 * context starts with the same first-Admin configuration, so the first Admin is {@link #FIRST_ADMIN_USERNAME} whichever
 * context starts first.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "management.server.port=0")
@AutoConfigureRestTestClient
@Import(ApiTestConfiguration.class)
public abstract class ApiTest {

    /** The instant the fake clock starts at in every test: 09:00 in Vietnam on a Monday. */
    protected static final Instant DEFAULT_NOW = Instant.parse("2026-06-01T02:00:00Z");

    protected static final String API_DOCUMENTATION = "/v3/api-docs";
    protected static final String STAFF_SIGN_IN = "/api/v1/auth/staff/sign-in";

    protected static final String FIRST_ADMIN_USERNAME = "first-admin";
    protected static final String FIRST_ADMIN_PASSWORD = "first-admin-test-password";

    /** A path no endpoint answers. */
    protected static final String UNKNOWN_ROUTE = "/api/v1/no-such-resource";

    private static final String HASH_PEPPER = "hash-pepper-for-tests-only-0123456789";
    private static final String SIGNING_JWK = newSigningJwk();
    /** The key PayOS signs the example webhook of its documentation with. */
    static final String PAYOS_CHECKSUM_KEY =
            "1a54716c8f0efb2744fb28b6e38b25da7f67a925d98bc1c18bd8faaecadd7675"; // gitleaks:allow

    private static final String FIREBASE_SERVICE_ACCOUNT = newFirebaseServiceAccount();

    private static final PostgreSQLContainer POSTGRES = PhsmsPostgres.newContainer();

    private static final MinioStorage STORAGE = new MinioStorage();

    static {
        // One of each for each test process; Testcontainers' Ryuk removes them when the JVM exits.
        Startables.deepStart(POSTGRES, STORAGE).join();
    }

    @DynamicPropertySource
    static void environment(DynamicPropertyRegistry registry) {
        environmentOfEveryInstance().forEach((name, value) -> registry.add(name, () -> value));
        registry.add("PHSMS_FIRST_ADMIN_USERNAME", () -> FIRST_ADMIN_USERNAME);
        registry.add("PHSMS_FIRST_ADMIN_PASSWORD", () -> FIRST_ADMIN_PASSWORD);
    }

    /** Starts another instance of the application on the same database, as if the application were restarted. */
    protected static AnotherInstance startAnotherInstance(Map<String, String> settings) {
        return AnotherInstance.start(environmentOfEveryInstance(), settings);
    }

    /** The environment every instance of the application needs, whatever its first-Admin configuration. */
    private static Map<String, String> environmentOfEveryInstance() {
        var environment = new HashMap<>(STORAGE.environment());
        environment.putAll(Map.of(
                "PHSMS_PAYOS_CLIENT_ID", "phsms-test",
                "PHSMS_PAYOS_API_KEY", "test",
                "PHSMS_PAYOS_CHECKSUM_KEY", PAYOS_CHECKSUM_KEY,
                "PHSMS_PAYOS_RETURN_URL", "https://app.example.com/payments"));
        environment.putAll(Map.of(
                "PHSMS_DB_URL",
                POSTGRES.getJdbcUrl(),
                "PHSMS_DB_OWNER_PASSWORD",
                PhsmsPostgres.OWNER_PASSWORD,
                "PHSMS_DB_APP_PASSWORD",
                PhsmsPostgres.APP_PASSWORD,
                "PHSMS_DB_JOBS_PASSWORD",
                PhsmsPostgres.JOBS_PASSWORD,
                "PHSMS_HASH_PEPPER",
                HASH_PEPPER,
                "PHSMS_JWT_SIGNING_JWK",
                SIGNING_JWK,
                "PHSMS_FIREBASE_PROJECT_ID",
                "phsms-test",
                "PHSMS_FIREBASE_SERVICE_ACCOUNT",
                FIREBASE_SERVICE_ACCOUNT,
                // Jobs run only when a test runs them, so none changes the records of another test in the background.
                "phsms.jobs.initial-delay",
                "P1D"));
        return environment;
    }

    protected RestTestClient api;
    protected MutableClock clock;
    protected FakePayOs payOs;
    protected FakeFirebaseTokenVerifier firebaseTokenVerifier;
    protected FakePushSender pushSender;
    private ScheduledTaskHolder scheduledTasks;
    private UnlistedRefusals unlistedRefusals;

    /** Takes the client and the fakes from the application context and puts every fake back in its initial state. */
    @BeforeEach
    void setUpApiAndFakes(
            @Autowired RestTestClient api,
            @Autowired MutableClock clock,
            @Autowired FakePayOs payOs,
            @Autowired FakeFirebaseTokenVerifier firebaseTokenVerifier,
            @Autowired FakePushSender pushSender,
            @Autowired ScheduledTaskHolder scheduledTasks,
            @Autowired UnlistedRefusals unlistedRefusals) {
        this.api = api;
        this.clock = clock;
        this.payOs = payOs;
        this.firebaseTokenVerifier = firebaseTokenVerifier;
        this.pushSender = pushSender;
        this.scheduledTasks = scheduledTasks;
        this.unlistedRefusals = unlistedRefusals;
        clock.set(DEFAULT_NOW);
        payOs.reset();
        firebaseTokenVerifier.reset();
        pushSender.reset();
    }

    /**
     * Fails the test when an endpoint refused a request with a code openapi/endpoint-refusals.txt does not list for it,
     * or with another status than openapi/error-codes.txt gives the code.
     */
    @AfterEach
    void expectOnlyListedRefusals() {
        assertThat(unlistedRefusals.take())
                .as("CONTRIBUTING.md › Java: when these refusals are meant, add their lines to "
                        + UnlistedRefusals.LISTED_REFUSALS
                        + ", in the order of their paths, and correct the statuses of "
                        + UnlistedRefusals.DESCRIBED_CODES)
                .isEmpty();
    }

    /**
     * Runs the scheduled job with this class and method name, such as {@code NoShowJob.markNoShows}, as the scheduler
     * does: on the jobs connection pool and under its lock. Fails the test when the job fails.
     */
    protected void runJob(String name) {
        scheduledTasks.getScheduledTasks().stream()
                .map(ScheduledTask::getTask)
                .filter(job -> job.toString().endsWith("." + name))
                .findAny()
                .orElseThrow(() -> new AssertionError("No scheduled job is named " + name))
                .getRunnable()
                .run();
    }

    /** Signs in as the first Admin and returns a client that sends the Admin's access token on every request. */
    protected RestTestClient asFirstAdmin() {
        return signedIn(signIn(FIRST_ADMIN_USERNAME, FIRST_ADMIN_PASSWORD));
    }

    /**
     * Returns a client signed in as a new staff member with the given role, {@code VETERINARIAN} or
     * {@code CUSTOMER_SERVICE_STAFF}, of a new Clinic, created through the API.
     */
    protected RestTestClient asNewStaffMember(String role) {
        return asNewStaffMember(role, createUniqueClinic());
    }

    /** Returns a client signed in as a new staff member with the given role of this Clinic, created through the API. */
    protected RestTestClient asNewStaffMember(String role, UUID clinicId) {
        var staffMember = createStaffMember(role, clinicId);
        return signedIn(signIn(staffMember.username(), staffMember.password()));
    }

    /**
     * Returns a client signed in with the given role: the first Admin for {@code ADMIN}, otherwise a new
     * {@code CUSTOMER} or a new staff member as for {@link #asNewStaffMember}.
     */
    protected RestTestClient signedInAs(String role) {
        return switch (role) {
            case "ADMIN" -> asFirstAdmin();
            case "CUSTOMER" -> signedIn(signInCustomer(uniquePhoneNumber()));
            default -> asNewStaffMember(role);
        };
    }

    /**
     * Creates a staff member with the given role, {@code VETERINARIAN} or {@code CUSTOMER_SERVICE_STAFF}, of a new
     * Clinic as the first Admin, failing the test if it is refused.
     */
    protected NewStaffMember createStaffMember(String role) {
        return createStaffMember(role, createUniqueClinic());
    }

    /** Creates a staff member with the given role of this Clinic as the first Admin, failing the test if refused. */
    protected NewStaffMember createStaffMember(String role, UUID clinicId) {
        var username = "staff-" + UUID.randomUUID();
        var password = "password-" + UUID.randomUUID();
        var created = asFirstAdmin()
                .post()
                .uri(STAFF)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", username, "password", password, "role", role, "clinicId", clinicId))
                .exchange()
                .expectStatus()
                .isCreated()
                .returnResult(Versioned.class)
                .getResponseBody();
        return new NewStaffMember(created.id(), username, password, clinicId, created.version());
    }

    /** Creates a uniquely named Clinic as the first Admin and returns its id, failing the test if it is refused. */
    protected UUID createUniqueClinic() {
        return createClinic(asFirstAdmin(), uniqueClinicName()).id();
    }

    /** Creates a uniquely named Service Category as the first Admin and returns its id, failing the test if refused. */
    protected UUID createUniqueServiceCategory() {
        return createServiceCategory(asFirstAdmin(), uniqueServiceCategoryName())
                .id();
    }

    /**
     * Creates a uniquely named Service at this fixed price as the first Admin and returns its id, failing the test if
     * refused.
     */
    protected UUID createUniqueService(long price) {
        return createService(
                        asFirstAdmin(), fixedPriceService(createUniqueServiceCategory(), uniqueServiceName(), price))
                .id();
    }

    /**
     * Creates a Customer without a Customer Account, Nguyễn Thị Hoa, as this Customer Service Staff member, and returns
     * the id of their Pet Vàng, failing the test if either is refused.
     */
    protected static UUID addPetOfNewCustomer(RestTestClient customerServiceStaff) {
        var customerId = createCustomer(customerServiceStaff, "Nguyễn Thị Hoa", uniquePhoneNumber());
        return addPetOfCustomer(customerServiceStaff, customerId, dog("Vàng"));
    }

    /** Creates a Vaccine for dogs whose next dose is due after this many days and returns its id. */
    protected UUID createVaccineForDogs(String name, int nextDoseIntervalDays) {
        return createVaccine(asFirstAdmin(), vaccine(name, "DOG", nextDoseIntervalDays, createUniqueService(250_000)))
                .id();
    }

    /** Starts a walk-in Visit of a new Pet with a new Veterinarian at this Clinic and returns its id. */
    protected UUID startWalkInVisitOfNewPet(RestTestClient customerServiceStaff, UUID clinicId) {
        return startVisit(
                customerServiceStaff,
                clinicId,
                addPetOfNewCustomer(customerServiceStaff),
                createStaffMember("VETERINARIAN", clinicId).id());
    }

    /** Gives this Pet the Vaccine now, at a new walk-in Visit at this Clinic. */
    protected void vaccinateAt(UUID vaccinatingClinicId, UUID petId, UUID givenVaccineId) {
        var visit = startVisitWithItsVeterinarian(vaccinatingClinicId, petId);
        vaccinate(visit.veterinarian(), visit.id(), givenVaccineId);
    }

    /** Starts a walk-in Visit of this Pet at this Clinic whose Veterinarian wrote an Internal Note. */
    protected void startVisitWithInternalNote(UUID visitedClinicId, UUID petId) {
        var visit = startVisitWithItsVeterinarian(visitedClinicId, petId);
        writeMedicalRecord(visit.veterinarian(), visit.id(), "Otitis externa", 0);
    }

    /** Starts a walk-in Visit of this Pet at this Clinic, with new staff members, and signs its Veterinarian in. */
    private StartedVisit startVisitWithItsVeterinarian(UUID visitedClinicId, UUID petId) {
        var veterinarian = createStaffMember("VETERINARIAN", visitedClinicId);
        var visitId = startVisit(
                asNewStaffMember("CUSTOMER_SERVICE_STAFF", visitedClinicId), visitedClinicId, petId, veterinarian.id());
        return new StartedVisit(visitId, signedIn(signIn(veterinarian.username(), veterinarian.password())));
    }

    /** Completes a walk-in Visit at this Clinic with one Service at this price and returns the id of its Invoice. */
    protected UUID unpaidInvoice(UUID clinicId, long total) {
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        var visitId = startWalkInVisitOfNewPet(customerServiceStaff, clinicId);
        addService(customerServiceStaff, visitId, createUniqueService(total));
        recordWeight(customerServiceStaff, visitId, 4.35);
        completeVisit(customerServiceStaff, visitId);
        return awaitInvoiceOfVisit(customerServiceStaff, visitId).id();
    }

    /** Issues an Invoice as {@link #unpaidInvoice} does, paid now in cash, and returns its id. */
    protected UUID paidInCash(UUID clinicId, long total) {
        var invoiceId = unpaidInvoice(clinicId, total);
        payInCash(asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId), invoiceId, total);
        return invoiceId;
    }

    /** Issues an Invoice as {@link #unpaidInvoice} does, paid now by bank transfer, and returns its id. */
    protected UUID paidByBankTransfer(UUID clinicId, long total) {
        var invoiceId = unpaidInvoice(clinicId, total);
        payByBankTransfer(asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId), invoiceId, api, payOs);
        return invoiceId;
    }

    /**
     * Returns a client of another instance signed in there as this staff member. That instance runs on the real clock,
     * on which the access tokens of this one have expired.
     */
    protected static RestTestClient signedInTo(AnotherInstance instance, NewStaffMember staffMember) {
        return signedInTo(instance, staffMember.username(), staffMember.password());
    }

    /** Returns a client as {@link #signedInTo(AnotherInstance, NewStaffMember)} does, also for the first Admin. */
    protected static RestTestClient signedInTo(AnotherInstance instance, String username, String password) {
        return withAccessToken(instance.api(), accessTokenIn(requestSignIn(instance.api(), username, password)));
    }

    /** Returns a client that sends the given access token on every request. */
    protected RestTestClient signedIn(String accessToken) {
        return withAccessToken(api, accessToken);
    }

    private static RestTestClient withAccessToken(RestTestClient client, String accessToken) {
        return client.mutate()
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .build();
    }

    /** Signs in a staff member and returns their access token, failing the test if sign-in is refused. */
    protected String signIn(String username, String password) {
        return accessTokenIn(requestSignIn(api, username, password));
    }

    private static String accessTokenIn(ResponseSpec signedIn) {
        return signedIn.expectStatus()
                .isOk()
                .returnResult(AccessToken.class)
                .getResponseBody()
                .accessToken();
    }

    /** Sends a staff sign-in request to the given instance and returns its response, whatever it is. */
    protected static ResponseSpec requestSignIn(RestTestClient instance, String username, String password) {
        return instance.post()
                .uri(STAFF_SIGN_IN)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", username, "password", password))
                .exchange();
    }

    /**
     * A Vietnamese mobile number in E.164 form, as Firebase gives it, that no other test uses: the test database is
     * shared and never reset, and a phone number belongs to at most one Customer.
     */
    protected static String uniquePhoneNumber() {
        return "+849" + String.format("%08d", NEXT_PHONE_NUMBER.getAndIncrement());
    }

    /** Counts up from a random start, so phone numbers never repeat within a test run and rarely across runs. */
    private static final AtomicInteger NEXT_PHONE_NUMBER =
            new AtomicInteger(ThreadLocalRandom.current().nextInt(90_000_000));

    /**
     * Signs in as the Customer with this phone number, as the mobile app does after Firebase verified it, and returns
     * the access token, failing the test if sign-in is refused.
     */
    protected String signInCustomer(String phoneNumber) {
        return accessTokenIn(requestCustomerSignIn(firebaseTokenVerifier.issueToken(phoneNumber)));
    }

    /** The OpenAPI document of the API, which describes its operations and types. */
    protected JsonNode documentation() {
        return JsonMapper.shared()
                .readTree(api.get()
                        .uri(API_DOCUMENTATION)
                        .exchange()
                        .expectStatus()
                        .isOk()
                        .returnResult(String.class)
                        .getResponseBody());
    }

    /** Sends a Customer sign-in request with this Firebase ID token and returns its response, whatever it is. */
    protected ResponseSpec requestCustomerSignIn(String firebaseIdToken) {
        return api.post()
                .uri("/api/v1/auth/customers/sign-in")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("idToken", firebaseIdToken))
                .exchange();
    }

    /** Runs the requests on one thread each, started together, and returns their results. */
    protected static List<String> atOnce(List<Callable<String>> requests) throws Exception {
        var start = new CyclicBarrier(requests.size());
        try (var threads = Executors.newFixedThreadPool(requests.size())) {
            var running = new ArrayList<Future<String>>();
            for (var request : requests) {
                running.add(threads.submit(() -> {
                    start.await();
                    return request.call();
                }));
            }
            var results = new ArrayList<String>();
            for (var result : running) {
                results.add(result.get());
            }
            return results;
        }
    }

    /** Runs the clock at the speed of the real one during these requests. */
    protected List<String> whileTimePasses(Callable<List<String>> requests) throws Exception {
        clock.start();
        try {
            return requests.call();
        } finally {
            clock.stop();
        }
    }

    /** The status of the response, such as {@code 201 CREATED}, for requests that race. */
    protected static String statusOf(ResponseSpec response) {
        return response.returnResult(String.class).getStatus().toString();
    }

    /** The error code of a refused request, or {@code accepted}, for requests that race. */
    protected static String codeOf(ResponseSpec response) {
        var code = response.returnResult(Refusal.class).getResponseBody().code();
        return code == null ? "accepted" : code;
    }

    /** Fails the test unless the request was refused because of the role of the person who sent it. */
    protected static void expectForbidden(ResponseSpec response) {
        response.expectStatus().isForbidden().expectBody().jsonPath("$.code").isEqualTo("access-denied");
    }

    /** Fails the test unless the request was refused with this status and error code. */
    protected static void expectRefused(ResponseSpec response, int status, String code) {
        response.expectStatus()
                .isEqualTo(status)
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo(code);
    }

    /** Fails the test unless the request was refused because of the value of this field. */
    protected static void expectInvalid(ResponseSpec response, String field) {
        response.expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("validation-failed")
                .jsonPath("$.errors[0].field")
                .isEqualTo(field);
    }

    /**
     * Fails the test unless both requests were answered with the same records, and at least one: two empty lists would
     * show nothing.
     */
    protected static void expectSameRecords(ResponseSpec response, ResponseSpec expected) {
        var records = expected.expectStatus().isOk().returnResult(String.class).getResponseBody();
        assertThat(records).isNotEqualTo("[]");
        response.expectStatus().isOk().expectBody().json(records, JsonCompareMode.STRICT);
    }

    /** Fails the test unless the list has exactly the records with these ids, in this order. */
    protected static RestTestClient.BodyContentSpec expectRecords(ResponseSpec response, UUID... ids) {
        var body = response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(ids.length);
        for (var i = 0; i < ids.length; i++) {
            body.jsonPath("$[" + i + "].id").isEqualTo(ids[i].toString());
        }
        return body;
    }

    /** The part of a sign-in response the helpers need. */
    private record AccessToken(String accessToken) {}

    /** The error code of a problem-details response; null when the request was accepted. */
    private record Refusal(String code) {}

    /** A Visit and a client signed in as its Veterinarian. */
    private record StartedVisit(UUID id, RestTestClient veterinarian) {}

    /** The id and version of a created record. */
    private record Versioned(UUID id, long version) {}

    /** A staff member created through the API, with the password they sign in with and the version last read. */
    protected record NewStaffMember(UUID id, String username, String password, UUID clinicId, long version) {}

    /** The JSON key of a service account Google does not know. It is only parsed: the push sender is a fake. */
    private static String newFirebaseServiceAccount() {
        try {
            var key = KeyPairGenerator.getInstance("RSA")
                    .generateKeyPair()
                    .getPrivate()
                    .getEncoded();
            return """
                    {"type": "service_account", "client_id": "test", "client_email": "test@example.com",
                     "private_key_id": "test",
                     "private_key": "-----BEGIN PRIVATE KEY-----\\n%s\\n-----END PRIVATE KEY-----"}
                    """.formatted(Base64.getEncoder().encodeToString(key));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Cannot generate the test service account", e);
        }
    }

    private static String newSigningJwk() {
        try {
            return new ECKeyGenerator(Curve.P_256).keyID("test").generate().toJSONString();
        } catch (JOSEException e) {
            throw new IllegalStateException("Cannot generate the test signing key", e);
        }
    }
}
