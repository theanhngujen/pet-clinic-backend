package vn.phsms.support;

import jakarta.persistence.EntityManager;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.shared.Actor;
import vn.phsms.shared.CurrentActor;
import vn.phsms.shared.DomainException;

/**
 * A test-only endpoint that exercises the shared web infrastructure (validation, problem details, logging) before any
 * module has endpoints of its own. It exists only on the test classpath.
 */
@RestController
public class ProbeController {

    private static final Logger log = LoggerFactory.getLogger(ProbeController.class);

    public static final String PATH = "/test/probe";
    public static final String DOMAIN_RULE_PATH = "/test/probe/domain-rule";
    public static final String FAILURE_PATH = "/test/probe/failure";
    public static final String UNAVAILABLE_SERVICE_PATH = "/test/probe/unavailable-service";
    public static final String DATABASE_FAILURE_PATH = "/test/probe/database-failure";
    public static final String DATABASE_FAILURE_CONSTRAINT = "probe_contact_phone_number_key";
    public static final String CUSTOMERS_ONLY_PATH = "/test/probe/customers-only";
    public static final String CURRENT_ACTOR_PATH = "/test/probe/current-actor";
    public static final String TYPED_INPUT_PATH = "/test/probe/typed-input";
    public static final String FAILURE_MESSAGE = "secret internal detail";
    public static final String LOG_MESSAGE = "Probe request handled";

    private final CurrentActor currentActor;
    private final EntityManager entityManager;

    ProbeController(CurrentActor currentActor, EntityManager entityManager) {
        this.currentActor = currentActor;
        this.entityManager = entityManager;
    }

    record ProbeRequest(@NotBlank String name) {}

    record ProbeResponse(String name) {}

    record TypedInput(
            @Nullable Integer number,
            @Nullable Boolean flag,
            @Nullable String text,
            @Nullable LocalDate date,
            @Nullable LocalTime time,
            @Nullable LocalDateTime dateTime) {}

    record BrokenRule(String code) {}

    record ProbeContact(String phoneNumber) {}

    @PostMapping(PATH)
    ProbeResponse probe(@Valid @RequestBody ProbeRequest request) {
        log.info(LOG_MESSAGE);
        return new ProbeResponse(request.name());
    }

    /** Reads one value of each type from the body and a date from the query, and answers what it understood. */
    @PostMapping(TYPED_INPUT_PATH)
    TypedInput readTypedInput(@RequestParam LocalDate date, @RequestBody TypedInput input) {
        return input;
    }

    @PostMapping(DOMAIN_RULE_PATH)
    void breakDomainRule(@RequestBody BrokenRule rule) {
        throw new DomainException(rule.code(), HttpStatus.CONFLICT, "The rule " + rule.code() + " was broken");
    }

    /** An endpoint only Customers may call, for checking how a wrong role is refused. */
    @GetMapping(CUSTOMERS_ONLY_PATH)
    @PreAuthorize("hasRole('CUSTOMER')")
    void customersOnly() {
        // Reached only with the right role.
    }

    /** The actor of the request as the services that check scope read it. */
    @GetMapping(CURRENT_ACTOR_PATH)
    Actor currentActor() {
        return currentActor.get();
    }

    @PostMapping(FAILURE_PATH)
    void fail() {
        throw new IllegalStateException(FAILURE_MESSAGE);
    }

    /** Fails as an endpoint does while an external service it needs does not answer. */
    @PostMapping(UNAVAILABLE_SERVICE_PATH)
    void needUnavailableService() {
        throw new DomainException(
                "probe-unavailable",
                HttpStatus.SERVICE_UNAVAILABLE,
                "The probe is not available right now; try again later",
                new IllegalStateException(FAILURE_MESSAGE));
    }

    /** Saves the phone number twice under a unique constraint, so PostgreSQL quotes it in the error it raises. */
    @PostMapping(DATABASE_FAILURE_PATH)
    @Transactional
    void failInTheDatabase(@RequestBody ProbeContact contact) {
        entityManager
                .createNativeQuery("create temporary table probe_contact (phone_number varchar(16) constraint "
                        + DATABASE_FAILURE_CONSTRAINT + " unique) on commit drop")
                .executeUpdate();
        entityManager
                .createNativeQuery("insert into probe_contact (phone_number) values (:phoneNumber), (:phoneNumber)")
                .setParameter("phoneNumber", contact.phoneNumber())
                .executeUpdate();
    }
}
