package vn.phsms;

import static com.tngtech.archunit.core.domain.properties.CanBeAnnotated.Predicates.annotatedWith;
import static com.tngtech.archunit.core.domain.properties.CanBeAnnotated.Predicates.metaAnnotatedWith;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Version;
import jakarta.servlet.http.Cookie;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.constantpool.StringEntry;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Gatherers;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.core.support.RepositoryFactorySupport;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.shared.JobsDatabase;
import vn.phsms.shared.Role;
import vn.phsms.support.MinioImage;
import vn.phsms.support.PostgresImage;

/** Checks the mechanical rules of CONTRIBUTING.md, so they never depend on a reviewer noticing. */
class CodeConventionsTest {

    private static final String API_PREFIX = "/api/v1";
    private static final JavaClasses CLASSES = new ClassFileImporter().importPackages("vn.phsms");

    /** Who may call each endpoint, so the diff of a pull request shows who gains or loses access. */
    private static final Path LISTED_ENDPOINT_ACCESS = Path.of("docs", "endpoint-access.txt");

    private static final Path ACTUAL_ENDPOINT_ACCESS = Path.of("target", "endpoint-access.txt");

    /** The codes each endpoint refuses with. ApiTest finds those it lacks; here are those that cannot be right. */
    private static final Path LISTED_ENDPOINT_REFUSALS =
            Path.of("src", "main", "resources", "openapi", "endpoint-refusals.txt");

    /** What the OpenAPI document says of each code. */
    private static final Path DESCRIBED_ERROR_CODES = Path.of("src", "main", "resources", "openapi", "error-codes.txt");

    /** What a request holds a date in. PostgreSQL stores fewer dates than each of them holds. */
    private static final Set<Class<?>> DATE_TYPES =
            Set.of(LocalDate.class, LocalDateTime.class, Instant.class, OffsetDateTime.class, ZonedDateTime.class);

    /** The controllers whose requests carry no access token, which SecurityConfiguration permits by their path. */
    private static final Set<String> CONTROLLERS_WITHOUT_ACCESS_TOKEN =
            Set.of("StaffSignInController", "CustomerSignInController", "PayOsWebhookController");

    /**
     * Declarations whose name is an avoided term of GLOSSARY.md but means another concept. Each is listed with its
     * type, so {@code RestTestClient client} is allowed and {@code Customer client} is not.
     */
    private static final Set<String> DECLARATIONS_NAMING_ANOTHER_CONCEPT = Set.of(
            "RestTestClient client", // the HTTP client a test sends requests with
            "var location", // the Location header
            "session", // the HTTP session Spring Security configures
            "var edit", // the body of an edit request
            "Map<String, Object> edit",
            "Map<String, String> cancellation", // the body of a cancel request
            "Callable<String> booking"); // the act of booking, run by several threads

    @Test
    void no_field_uses_autowired_injection() {
        noFields()
                .should()
                .beAnnotatedWith(Autowired.class)
                .because("CONTRIBUTING.md › Java: use constructor injection with final fields")
                .check(CLASSES);
    }

    @Test
    void only_the_shared_module_reads_the_constraint_a_database_error_names() {
        noClasses()
                .that()
                .resideOutsideOfPackage("vn.phsms.shared..")
                .should()
                .dependOnClassesThat()
                .haveFullyQualifiedName("org.hibernate.exception.ConstraintViolationException")
                .because("CONTRIBUTING.md › Logging: recognise an expected violation with DatabaseConstraint")
                .check(CLASSES);
    }

    /** A DTO holding an entity or an embeddable makes the entity's shape the JSON contract. */
    @Test
    void dtos_hold_no_jpa_entity_or_embeddable() {
        fields().that()
                .areDeclaredInClassesThat()
                .resideInAPackage("..dto..")
                .and()
                .areNotStatic()
                .should(holdNoJpaEntityOrEmbeddable())
                .because("CONTRIBUTING.md › Java: DTOs are Java records, mapped by hand")
                .allowEmptyShould(true)
                .check(CLASSES);
    }

    /** The OpenAPI document names a type without its package or enclosing type, and keeps one of each name. */
    @Test
    void no_two_dto_records_share_a_simple_name() {
        var recordsByName = CLASSES.stream()
                .filter(JavaClass::isRecord)
                .filter(type -> type.getPackageName().endsWith(".dto")
                        || type.getSimpleName().matches(".+(Request|Response)"))
                .collect(Collectors.groupingBy(
                        JavaClass::getSimpleName, Collectors.mapping(JavaClass::getName, Collectors.toList())));

        assertThat(recordsByName).isNotEmpty();
        assertThat(recordsByName.values())
                .as("CONTRIBUTING.md › Java: a record nested in a DTO has a name no other DTO has")
                .allSatisfy(records -> assertThat(records).hasSize(1));
    }

    /**
     * Spring runs every fixedDelay job on the one thread of the scheduler, and each other run on a thread of its own.
     */
    @Test
    void a_slow_scheduled_job_holds_up_no_other() {
        methods()
                .that()
                .areAnnotatedWith(Scheduled.class)
                .should(leaveTheSchedulerThreadFree())
                .because("CONTRIBUTING.md › Java: a job runs at a fixedRate")
                .check(CLASSES);
    }

    /** The fakes are what shows the mistake: a call inside a transaction works until the real service is slow. */
    @Test
    void fakes_of_external_services_refuse_calls_inside_a_transaction() {
        methods()
                .that()
                .areDeclaredInClassesThat()
                .resideInAPackage("vn.phsms.support.fakes")
                .and(implementAnInterfaceOfTheApplication())
                .should(refuseToRunInsideATransaction())
                .because("CONTRIBUTING.md › Java: an external service is called with no transaction open")
                .check(CLASSES);
    }

    /**
     * Spring injects the application pool when a job, or a component it takes, asks for a repository, a service or a
     * transaction manager without {@code @JobsDatabase}, and every other test still passes.
     */
    @Test
    void scheduled_jobs_reach_their_records_on_the_jobs_connection_pool() {
        classes()
                .that(areScheduledJobsOrComponentsTheyTake())
                .should(takeDatabaseAccessOnlyFromTheJobsPool())
                .because("CONTRIBUTING.md › Java: a job uses the jobs connection pool and the facades of other modules")
                .check(CLASSES);
    }

    /** The application role reads the same tables, so a report that forgets the report role passes every other test. */
    @Test
    void reports_run_every_query_under_the_report_role() throws IOException {
        var takesReportRole = Pattern.compile("\\.sql\\(\"set local role phsms_report\"\\)\\.update\\(\\);");
        var reportingModule = Path.of("src", "main", "java", "vn", "phsms", "reporting");

        var linesWithQuery = javaSourceLines().stream()
                .filter(line -> line.path().startsWith(reportingModule))
                .gather(Gatherers.windowSliding(2))
                .filter(lines -> lines.getLast().text().contains(".sql("))
                .filter(lines ->
                        !takesReportRole.matcher(lines.getLast().text()).find())
                .toList();
        assertThat(linesWithQuery).as("queries read from the reporting module").isNotEmpty();

        assertThat(linesWithQuery)
                .as("ADR 0004: take the report role on the line before each query, as ReportService.asReportRole does")
                .allMatch(lines ->
                        takesReportRole.matcher(lines.getFirst().text()).find());
    }

    /** PostgreSQL ignores {@code set local} outside a transaction, and the query runs as the application role. */
    @Test
    void reports_query_inside_a_transaction() {
        noClasses()
                .that()
                .resideInAPackage("vn.phsms.reporting..")
                .and()
                .areNotAnnotatedWith(Transactional.class)
                .should()
                .dependOnClassesThat()
                .areAssignableTo(JdbcClient.class)
                .because("ADR 0004: reports run under the report role, which lasts for one transaction")
                .check(CLASSES);
    }

    /** An unbounded number overflows once it is multiplied, summed or added to a date. */
    @Test
    void numbers_in_request_bodies_have_an_upper_bound() {
        fields().that(areInARequestBody())
                .and(holdANumber())
                .and()
                .doNotHaveName("version") // only compared with the stored one
                .should()
                .beAnnotatedWith(Max.class)
                .orShould()
                .beAnnotatedWith(Digits.class)
                .because("CONTRIBUTING.md › Java: a number in a request body has an upper bound")
                .check(CLASSES);
    }

    /** Spring decodes a cookie taken as a String before the controller runs, and fails on a malformed one. */
    @Test
    void controllers_take_cookies_undecoded() {
        methods()
                .should(takeCookiesAsServletCookies())
                .because("CONTRIBUTING.md › Java: a controller takes a cookie as @CookieValue Cookie")
                .check(CLASSES);
    }

    @Test
    void jpa_entities_have_no_public_setters() {
        methods()
                .that()
                .areDeclaredInClassesThat()
                .areAnnotatedWith(Entity.class)
                .and()
                .haveNameMatching("set[A-Z].*")
                .should()
                .notBePublic()
                .because("CONTRIBUTING.md › Java: state changes go through business methods")
                .allowEmptyShould(true)
                .check(CLASSES);
    }

    @Test
    void jpa_entities_have_no_method_named_after_their_version_field() {
        classes()
                .that()
                .areAnnotatedWith(Entity.class)
                .should(haveNoMethodNamedAfterTheirVersionField())
                .because("CONTRIBUTING.md › Java: Spring Data calls a method named after the @Version field"
                        + " to tell new entities from saved ones")
                .allowEmptyShould(true)
                .check(CLASSES);
    }

    @Test
    void rest_endpoints_are_mapped_under_the_api_prefix() {
        methods()
                .that()
                .areDeclaredInClassesThat()
                .areAnnotatedWith(RestController.class)
                .and()
                .areDeclaredInClassesThat()
                .resideOutsideOfPackage("vn.phsms.support..")
                .and(annotatedWith(RequestMapping.class).or(metaAnnotatedWith(RequestMapping.class)))
                .should(beMappedUnder(API_PREFIX))
                .because("CONTRIBUTING.md › Naming: REST paths are under " + API_PREFIX)
                .allowEmptyShould(true)
                .check(CLASSES);
    }

    @Test
    void every_endpoint_says_who_may_call_it() {
        var withoutRule = endpoints()
                .filter(endpoint -> !needsNoAccessToken(endpoint))
                .filter(endpoint -> accessRuleOf(endpoint) == null)
                .map(JavaMethod::getFullName)
                .toList();
        assertThat(withoutRule)
                .as("CONTRIBUTING.md › Java: without @PreAuthorize everyone signed in, Customers too, may call it")
                .isEmpty();
    }

    @Test
    void access_to_every_endpoint_is_the_one_listed_in_docs() throws IOException {
        var actual = endpoints()
                .flatMap(CodeConventionsTest::accessTo)
                .sorted(Comparator.comparing(EndpointAccess::path).thenComparing(EndpointAccess::httpMethod))
                .map(EndpointAccess::line)
                .toList();
        Files.write(ACTUAL_ENDPOINT_ACCESS, actual);
        var listed = Files.readAllLines(LISTED_ENDPOINT_ACCESS);
        var changes = Stream.concat(
                        listed.stream().filter(line -> !actual.contains(line)).map(line -> "- " + line),
                        actual.stream().filter(line -> !listed.contains(line)).map(line -> "+ " + line))
                .toList();
        assertThat(changes)
                .as("Who may call an endpoint changed. When that is meant, copy " + ACTUAL_ENDPOINT_ACCESS + " to "
                        + LISTED_ENDPOINT_ACCESS)
                .isEmpty();
    }

    @Test
    void refusals_listed_in_docs_are_in_order_and_of_existing_endpoints_and_codes() throws IOException {
        var refusal = Pattern.compile("(\\w+) +(\\S+) +(\\S+)");
        var endpoints = endpoints()
                .flatMap(CodeConventionsTest::accessTo)
                .map(EndpointAccess::endpoint)
                .collect(Collectors.toSet());
        var application = javaSourceLines().stream()
                .filter(line -> line.path().startsWith(Path.of("src", "main")))
                .map(SourceLine::text)
                .collect(Collectors.joining("\n"));
        var listed = Files.readAllLines(LISTED_ENDPOINT_REFUSALS);

        var outdated = listed.stream()
                .filter(line -> {
                    var parts = refusal.matcher(line);
                    return !parts.matches()
                            || !endpoints.contains(parts.group(1) + " " + parts.group(2))
                            || !application.contains("\"" + parts.group(3) + "\"");
                })
                .toList();

        assertThat(outdated)
                .as("Remove these lines of " + LISTED_ENDPOINT_REFUSALS + ": no such endpoint or code exists")
                .isEmpty();
        assertThat(listed)
                .as(LISTED_ENDPOINT_REFUSALS + " is in the order of its paths, methods and codes, each line once")
                .isEqualTo(listed.stream()
                        .distinct()
                        .sorted(Comparator.comparing((String line) -> line.split(" +")[1])
                                .thenComparing(Comparator.naturalOrder()))
                        .toList());
    }

    @Test
    void every_listed_error_code_is_described_for_the_api_documentation() throws IOException {
        var codesOfAnyEndpoint = Set.of(
                "access-denied",
                "internal-error",
                "invalid-request",
                "malformed-request",
                "unauthenticated",
                "validation-failed");
        var expected = new TreeSet<>(codesOfAnyEndpoint);
        for (var line : Files.readAllLines(LISTED_ENDPOINT_REFUSALS)) {
            expected.add(line.substring(line.lastIndexOf(' ') + 1));
        }

        var described = Files.readAllLines(DESCRIBED_ERROR_CODES);

        assertThat(described)
                .as("A line of " + DESCRIBED_ERROR_CODES + " is a code, its status and a sentence")
                .allMatch(line -> line.matches("[a-z-]+ +[45]\\d\\d [A-Z].*\\."));
        assertThat(described.stream().map(line -> line.split(" +")[0]))
                .as(DESCRIBED_ERROR_CODES + " describes each code of " + LISTED_ENDPOINT_REFUSALS
                        + " once, in alphabetical order, and no other")
                .containsExactlyElementsOf(expected);
    }

    /** {@code AnswerExtremeDatesTest} finds a missing endpoint too, but only once the whole application runs. */
    @Test
    void every_endpoint_that_takes_a_date_is_tested_with_extreme_dates() throws IOException {
        var endpointInTest = Pattern.compile("\"([A-Z]+ " + API_PREFIX + "/[^\"]*)\"");
        var tested = endpointInTest
                .matcher(Files.readString(
                        Path.of("src", "test", "java", "vn", "phsms", "shared", "AnswerExtremeDatesTest.java")))
                .results()
                .map(found -> found.group(1))
                .collect(Collectors.toCollection(TreeSet::new));

        var takingADate = endpoints()
                .filter(CodeConventionsTest::takesADate)
                .flatMap(CodeConventionsTest::accessTo)
                .map(EndpointAccess::endpoint)
                .collect(Collectors.toCollection(TreeSet::new));

        assertThat(tested)
                .as("AnswerExtremeDatesTest.requestsTakingADate has a request for every endpoint that takes a date")
                .isNotEmpty()
                .containsExactlyInAnyOrderElementsOf(takingADate);
    }

    /** A code named where it is not thrown stays there when the method that throws it changes. */
    @Test
    void javadocs_name_only_the_error_codes_their_class_throws() throws IOException {
        var javadoc = Pattern.compile("^\\s*/?\\*.*");
        var word = Pattern.compile("[a-z]+(?:-[a-z]+)+");
        var codes = Files.readAllLines(LISTED_ENDPOINT_REFUSALS).stream()
                .map(line -> line.substring(line.lastIndexOf(' ') + 1))
                .collect(Collectors.toSet());
        var linesByClass = javaSourceLines().stream()
                .filter(line -> line.path().startsWith(Path.of("src", "main")))
                .filter(line -> isEntityServiceOrFacade(line.path()))
                .collect(Collectors.groupingBy(SourceLine::path, TreeMap::new, Collectors.toList()));
        assertThat(linesByClass).as("entities, services and facades").isNotEmpty();

        var namedElsewhere = new ArrayList<String>();
        linesByClass.values().forEach(lines -> {
            var source = lines.stream().map(SourceLine::text).collect(Collectors.joining("\n"));
            lines.stream()
                    .filter(line -> javadoc.matcher(line.text()).matches())
                    .forEach(line -> word.matcher(line.text())
                            .results()
                            .map(MatchResult::group)
                            .filter(codes::contains)
                            // Thrown by its own exception, which every entity with a version throws.
                            .filter(code -> !code.equals("concurrent-modification"))
                            .filter(code -> !source.contains("\"" + code + "\""))
                            .forEach(code -> namedElsewhere.add(line + " " + code)));
        });

        assertThat(namedElsewhere)
                .as("CONTRIBUTING.md › Java: link to the method that throws the code, as in"
                        + " \"Fails as {@link PetService#get} does\"")
                .isEmpty();
    }

    @Test
    void test_methods_are_named_as_snake_case_sentences() {
        methods()
                .that()
                .areAnnotatedWith(Test.class)
                .or()
                .areAnnotatedWith(ParameterizedTest.class)
                .should()
                .haveNameMatching("[a-z0-9]+(_[a-z0-9]+)+")
                .because("CONTRIBUTING.md › Tests: name test methods as snake_case sentences")
                .check(CLASSES);
    }

    /** A helper that a second test needs belongs in {@code ApiTest} or the module's {@code <Module>Api}. */
    @Test
    void no_two_test_classes_declare_the_same_private_helper() {
        var helpersBySignature = CLASSES.stream()
                .filter(testClass -> testClass.getSimpleName().endsWith("Test"))
                .flatMap(testClass -> testClass.getMethods().stream())
                .filter(method -> method.getModifiers().contains(JavaModifier.PRIVATE))
                .filter(method -> !method.getModifiers().contains(JavaModifier.SYNTHETIC))
                .collect(Collectors.groupingBy(
                        CodeConventionsTest::signatureOf,
                        Collectors.mapping(method -> method.getOwner().getSimpleName(), Collectors.toSet())));

        helpersBySignature.values().removeIf(owners -> owners.size() == 1);

        assertThat(helpersBySignature)
                .as("CONTRIBUTING.md › Tests: move these helpers to ApiTest or the module's <Module>Api")
                .isEmpty();
    }

    /**
     * Finds a helper copied under another name, with other parameter names. Short bodies are left out: they mostly call
     * one shared helper with the values of their test.
     */
    @Test
    void no_two_test_files_have_a_private_helper_with_the_same_body() throws IOException {
        var minBodyLength = 100;
        var helper = Pattern.compile("(?ms)^    private [^=;(]*?\\b([a-z]\\w*)\\(([^)]*)\\)[^{;]*\\{\n(.*?)^    }$");
        var helpersByBody = new TreeMap<String, Map<String, String>>();
        try (var sources = Files.walk(Path.of("src", "test", "java"))) {
            for (var source :
                    sources.filter(path -> path.toString().endsWith(".java")).toList()) {
                helper.matcher(Files.readString(source).replace("\r\n", "\n"))
                        .results()
                        .forEach(found -> helpersByBody
                                .computeIfAbsent(
                                        withoutParameterNames(found.group(3), found.group(2)), body -> new TreeMap<>())
                                .put(source.getFileName().toString(), found.group(1)));
            }
        }
        assertThat(helpersByBody).as("private helpers read from the tests").isNotEmpty();

        var copies = helpersByBody.entrySet().stream()
                .filter(helpers -> helpers.getKey().length() >= minBodyLength)
                .map(Map.Entry::getValue)
                .filter(nameByFile -> nameByFile.size() > 1)
                .toList();

        assertThat(copies)
                .as("CONTRIBUTING.md › Tests: move these helpers to ApiTest or the module's <Module>Api")
                .isEmpty();
    }

    /** A chain written in the middle of a test is no helper, so the checks of copied helpers do not see it. */
    @Test
    void tests_check_the_field_of_a_validation_error_with_expect_invalid() throws IOException {
        var firstField = Pattern.compile("errors\\[\\d+]\\.field");
        // ReportErrorsWithCodesTest tests the shape of the errors themselves.
        var filesThatMayReadIt = Set.of("ApiTest.java", "ReportErrorsWithCodesTest.java");
        var filesReadingIt = javaSourceLines().stream()
                .filter(line -> firstField.matcher(line.text()).find())
                .map(line -> line.path().getFileName().toString())
                .collect(Collectors.toCollection(TreeSet::new));
        assertThat(filesReadingIt).as("files that read the field").containsAll(filesThatMayReadIt);

        filesReadingIt.removeAll(filesThatMayReadIt);

        assertThat(filesReadingIt)
                .as("CONTRIBUTING.md › Tests: check a validation-failed with ApiTest.expectInvalid")
                .isEmpty();
    }

    /** A test that writes a path again repeats a request that {@code <Module>Api} holds, whatever its helper's name. */
    @Test
    void no_two_test_files_write_the_same_endpoint_path() throws IOException {
        var filesByPath = pathsWrittenInTests()
                .collect(Collectors.groupingBy(
                        Map.Entry::getKey,
                        TreeMap::new,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toCollection(TreeSet::new))));
        assertThat(filesByPath).as("endpoint paths read from the tests").isNotEmpty();

        filesByPath.values().removeIf(files -> files.size() == 1);

        assertThat(filesByPath)
                .as("CONTRIBUTING.md › Tests: use the request or path constant of the module's <Module>Api")
                .isEmpty();
    }

    /** {@code <Module>Api} joins most paths from constants, so the source shows no path that repeats another. */
    @Test
    void no_test_writes_an_endpoint_path_that_a_module_api_joins_from_constants() throws IOException {
        var pathsOfModuleApis = new TreeSet<String>();
        for (var type : CLASSES) {
            if (type.getSimpleName().endsWith("Api")) {
                pathsOfModuleApis.addAll(compiledStringsOf(type.reflect()));
            }
        }
        assertThat(pathsOfModuleApis)
                .as("strings the module Apis are compiled to")
                .contains(API_PREFIX + "/staff/{id}/move");

        var pathsWrittenAgain = pathsWrittenInTests()
                .filter(path -> !path.getValue().endsWith("Api.java"))
                .filter(path -> pathsOfModuleApis.contains(path.getKey()))
                .toList();

        assertThat(pathsWrittenAgain)
                .as("CONTRIBUTING.md › Tests: use the request or path constant of the module's <Module>Api")
                .isEmpty();
    }

    /** Without {@code // given}, a test takes all its setup from {@code @BeforeEach}. */
    @Test
    void api_tests_have_one_when_section_and_then_a_then_section() throws IOException {
        // ApiTest itself, or a class With... that extends it. This class and ModularityTest extend nothing.
        var apiTest = Pattern.compile("(?m)^class \\w+ extends \\w+");
        var test = Pattern.compile("(?ms)^    @(?:Parameterized|Repeated)?Test\\b.*?^    }$");
        var name = Pattern.compile("(?m)^    void (\\w+)\\(");
        var sections = Pattern.compile("(?s)// when\\b.*// then\\b");
        var when = Pattern.compile("// when\\b");
        var testsBySource = new TreeMap<Path, List<String>>();
        try (var sources = Files.walk(Path.of("src", "test"))) {
            for (var source : sources.filter(path -> path.toString().endsWith("Test.java"))
                    .toList()) {
                var code = Files.readString(source).replace("\r\n", "\n");
                if (apiTest.matcher(code).find()) {
                    testsBySource.put(
                            source,
                            test.matcher(code).results().map(MatchResult::group).toList());
                }
            }
        }
        assertThat(testsBySource.values())
                .as("tests read from the source")
                .isNotEmpty()
                .noneMatch(List::isEmpty);

        var withOtherSections = testsBySource.entrySet().stream()
                .flatMap(source -> source.getValue().stream()
                        .filter(code -> !sections.matcher(code).find()
                                || when.matcher(code).results().count() > 1)
                        .map(code -> source.getKey() + " "
                                + name.matcher(code)
                                        .results()
                                        .map(found -> found.group(1))
                                        .toList()))
                .toList();

        assertThat(withOtherSections)
                .as("CONTRIBUTING.md › Tests: separate each test into given, when, and then sections, with one // when")
                .isEmpty();
    }

    /** A race test that fails usually fails every time, each after a wait. */
    @Test
    void repeated_tests_stop_at_the_first_failure() {
        methods()
                .that()
                .areAnnotatedWith(RepeatedTest.class)
                .should(stopAtTheFirstFailure())
                .because("CONTRIBUTING.md › Tests: @RepeatedTest takes failureThreshold = 1")
                .check(CLASSES);
    }

    /**
     * A method name too long for its signature line makes the formatter put {@code void} on a line of its own, which
     * still passes Spotless; test sentences are the names that grow that long.
     */
    @Test
    void method_names_leave_their_signature_on_one_line() throws IOException {
        var returnTypeAlone = Pattern.compile("^\\s*(?:(?:public|protected|private|static|final)\\s+)*void\\s*$");

        var brokenSignatures = javaSourceLines().stream()
                .filter(line -> returnTypeAlone.matcher(line.text()).matches())
                .map(SourceLine::toString)
                .toList();

        assertThat(brokenSignatures)
                .as("CONTRIBUTING.md › Tests: shorten these test sentences so the signature fits in 120 columns")
                .isEmpty();
    }

    /** Spotless wraps code and comments, so what is left is a string or a word that it cannot break. */
    @Test
    void source_lines_fit_in_120_columns() throws IOException {
        var maxColumns = 120;

        var longLines = javaSourceLines().stream()
                .filter(line -> line.text().codePointCount(0, line.text().length()) > maxColumns)
                .map(SourceLine::toString)
                .toList();

        assertThat(longLines)
                .as("CONTRIBUTING.md › Formatting: run spotless:apply, then shorten by hand the lines it leaves")
                .isEmpty();
    }

    /** Compares whole names only: {@code owner} and {@code Owner} are found; {@code ownerId} is the reviewer's. */
    @Test
    void variables_and_types_are_not_named_with_avoided_glossary_terms() throws IOException {
        var comment = Pattern.compile("^\\s*(?://|/?\\*).*");
        var declaration = Pattern.compile("\\b(?:class|record|enum|interface)\\s+\\w+"
                + "|\\b(?:var|boolean|int|long|double|[A-Z]\\w*(?:<[^()]*>)?)(?:\\[])?\\s+\\w+(?=\\s*(?:[=,;:)]|->|$))"
                + "|\\b\\w+(?=\\s*->)");
        var avoidedTerms = avoidedGlossaryTerms();

        var avoidedDeclarations = javaSourceLines().stream()
                .filter(line -> !comment.matcher(line.text()).matches())
                .flatMap(line -> declaration
                        .matcher(line.text())
                        .results()
                        .map(MatchResult::group)
                        .filter(declared -> avoidedTerms.contains(withoutWordBreaks(nameIn(declared))))
                        .filter(declared -> !DECLARATIONS_NAMING_ANOTHER_CONCEPT.contains(declared))
                        .map(declared -> line + " " + declared))
                .toList();

        assertThat(avoidedDeclarations)
                .as("CONTRIBUTING.md › Naming: use the GLOSSARY.md term, or list the declaration in"
                        + " DECLARATIONS_NAMING_ANOTHER_CONCEPT when it names another concept")
                .isEmpty();
    }

    @Test
    void flyway_migrations_use_a_timestamp_version() throws IOException {
        var migrationName = Pattern.compile("V\\d{14}__[a-z0-9_]+\\.sql");

        var migrations = new PathMatchingResourcePatternResolver().getResources("classpath*:db/migration/*");

        assertThat(migrations).isNotEmpty();
        assertThat(migrations)
                .allSatisfy(migration -> assertThat(migration.getFilename())
                        .as("CONTRIBUTING.md › Naming: Flyway migrations use a timestamp version")
                        .matches(migrationName));
    }

    @Test
    void tests_run_against_the_postgres_image_of_docker_compose() throws IOException {
        assertThat(imageInDockerCompose("postgres")).isEqualTo(PostgresImage.NAME);
    }

    @Test
    void tests_run_against_the_minio_image_of_docker_compose() throws IOException {
        assertThat(imageInDockerCompose("minio")).isEqualTo(MinioImage.NAME);
    }

    private static String imageInDockerCompose(String service) throws IOException {
        var serviceWithImage = Pattern.compile("(?m)^  " + service + ":\\R(?:    .*\\R)*?    image: (\\S+)");
        var matcher = serviceWithImage.matcher(Files.readString(Path.of("docker-compose.yml")));
        assertThat(matcher.find())
                .as("docker-compose.yml has a %s service with an image", service)
                .isTrue();
        return matcher.group(1);
    }

    private static DescribedPredicate<JavaMethod> implementAnInterfaceOfTheApplication() {
        return DescribedPredicate.describe(
                "implement an interface of the application",
                method -> method.getOwner().getAllRawInterfaces().stream()
                        .filter(type -> type.getPackageName().startsWith("vn.phsms"))
                        .anyMatch(type -> type.tryGetMethod(
                                        method.getName(),
                                        method.getRawParameterTypes().stream()
                                                .map(JavaClass::getName)
                                                .toArray(String[]::new))
                                .isPresent()));
    }

    private static ArchCondition<JavaMethod> refuseToRunInsideATransaction() {
        return new ArchCondition<>("call ExternalCall.refuseInsideTransaction") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                if (method.getMethodCallsFromSelf().stream()
                        .noneMatch(call -> call.getName().equals("refuseInsideTransaction"))) {
                    events.add(SimpleConditionEvent.violated(
                            method, method.getFullName() + " accepts a call inside a transaction"));
                }
            }
        };
    }

    private static ArchCondition<JavaMethod> leaveTheSchedulerThreadFree() {
        return new ArchCondition<>("run at a fixedRate") {
            @Override
            public void check(JavaMethod job, ConditionEvents events) {
                var annotation = job.getAnnotationOfType(Scheduled.class);
                if (annotation.fixedDelay() >= 0
                        || !annotation.fixedDelayString().isEmpty()) {
                    events.add(SimpleConditionEvent.violated(job, job.getFullName() + " runs at a fixedDelay"));
                }
            }
        };
    }

    private static DescribedPredicate<JavaClass> areScheduledJobsOrComponentsTheyTake() {
        var found = new HashSet<JavaClass>();
        CLASSES.stream()
                .filter(type -> type.getMethods().stream().anyMatch(method -> method.isAnnotatedWith(Scheduled.class)))
                .forEach(job -> addWithComponentsTaken(job, found));
        return DescribedPredicate.describe("are scheduled jobs or components they take", found::contains);
    }

    /** Facades are {@code @Service}, not {@code @Component}: they use the application pool, as they may. */
    private static void addWithComponentsTaken(JavaClass type, Set<JavaClass> found) {
        if (found.add(type)) {
            type.getConstructors().stream()
                    .flatMap(constructor -> constructor.getRawParameterTypes().stream())
                    .filter(taken -> taken.isAnnotatedWith(Component.class))
                    .forEach(taken -> addWithComponentsTaken(taken, found));
        }
    }

    /** Looks at what the constructor takes, since fields are never injected. */
    private static ArchCondition<JavaClass> takeDatabaseAccessOnlyFromTheJobsPool() {
        var databaseAccess = List.of(
                DataSource.class,
                EntityManager.class,
                EntityManagerFactory.class,
                JdbcClient.class,
                JdbcOperations.class,
                RepositoryFactorySupport.class,
                TransactionManager.class,
                TransactionOperations.class);
        return new ArchCondition<>("take database access only from the jobs pool") {
            @Override
            public void check(JavaClass job, ConditionEvents events) {
                for (var constructor : job.getConstructors()) {
                    for (var parameter : constructor.getParameters()) {
                        var type = parameter.getRawType();
                        var onApplicationPool = type.isAssignableTo(Repository.class)
                                || type.isAnnotatedWith(Service.class)
                                        && !type.getSimpleName().endsWith("Facade")
                                || databaseAccess.stream().anyMatch(type::isAssignableTo)
                                        && !parameter.isAnnotatedWith(JobsDatabase.class);
                        if (onApplicationPool) {
                            events.add(SimpleConditionEvent.violated(
                                    job, job.getName() + " takes " + type.getName() + " on the application pool"));
                        }
                    }
                }
            }
        };
    }

    private static ArchCondition<JavaMethod> takeCookiesAsServletCookies() {
        return new ArchCondition<>("take cookies as servlet cookies") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                method.getParameters().stream()
                        .filter(parameter -> parameter.isAnnotatedWith(CookieValue.class))
                        .filter(parameter -> !parameter.getRawType().isEquivalentTo(Cookie.class))
                        .forEach(parameter -> events.add(SimpleConditionEvent.violated(
                                method, parameter.getDescription() + " takes a decoded cookie")));
            }
        };
    }

    /** The fields of every type a controller reads as a request body, and of the types nested in them. */
    private static DescribedPredicate<JavaField> areInARequestBody() {
        var bodies = new HashSet<JavaClass>();
        CLASSES.stream()
                .filter(controller -> controller.isAnnotatedWith(RestController.class))
                .filter(controller -> !controller.getPackageName().startsWith("vn.phsms.support"))
                .flatMap(controller -> controller.getMethods().stream())
                .flatMap(method -> method.getParameters().stream())
                .filter(parameter -> parameter.isAnnotatedWith(RequestBody.class))
                .forEach(parameter -> addWithNestedTypes(parameter.getRawType(), bodies));
        return DescribedPredicate.describe(
                "are in a request body",
                field -> !field.getModifiers().contains(JavaModifier.STATIC) && bodies.contains(field.getOwner()));
    }

    private static void addWithNestedTypes(JavaClass type, Set<JavaClass> found) {
        if (type.getPackageName().startsWith("vn.phsms") && found.add(type)) {
            type.getFields().stream()
                    .flatMap(field -> field.getAllInvolvedRawTypes().stream())
                    .forEach(nested -> addWithNestedTypes(nested, found));
        }
    }

    /** Whether a date, or a date with a time, is in the path, the query or the body of the request. */
    private static boolean takesADate(JavaMethod endpoint) {
        var parameterTypes = endpoint.getParameters().stream()
                .flatMap(parameter -> parameter.getType().getAllInvolvedRawTypes().stream())
                .toList();
        var applicationTypes = new HashSet<JavaClass>();
        parameterTypes.forEach(type -> addWithNestedTypes(type, applicationTypes));
        var fieldTypes = applicationTypes.stream()
                .flatMap(type -> type.getFields().stream())
                .flatMap(field -> field.getAllInvolvedRawTypes().stream());
        return Stream.concat(parameterTypes.stream(), fieldTypes)
                .anyMatch(type -> DATE_TYPES.stream().anyMatch(type::isEquivalentTo));
    }

    private static boolean isEntityServiceOrFacade(Path source) {
        return source.getParent().endsWith("entity")
                || source.getParent().endsWith("service")
                || source.toString().endsWith("Facade.java");
    }

    private static DescribedPredicate<JavaField> holdANumber() {
        var primitiveNumbers = Set.of("byte", "short", "int", "long", "float", "double");
        return DescribedPredicate.describe(
                "hold a number",
                field -> field.getRawType().isAssignableTo(Number.class)
                        || primitiveNumbers.contains(field.getRawType().getName()));
    }

    private static String signatureOf(JavaMethod method) {
        return method.getName()
                + method.getRawParameterTypes().stream()
                        .map(JavaClass::getSimpleName)
                        .collect(Collectors.joining(", ", "(", ")"));
    }

    /** The body without whitespace, with each parameter replaced by its position. */
    private static String withoutParameterNames(String body, String parameters) {
        var names = Pattern.compile("\\s(\\w+)(?=\\s*(?:,|$))")
                .matcher(parameters)
                .results()
                .map(found -> found.group(1))
                .toList();
        for (var position = 0; position < names.size(); position++) {
            body = body.replaceAll("\\b" + names.get(position) + "\\b", "#" + position);
        }
        return body.replaceAll("\\s", "");
    }

    private static Set<String> avoidedGlossaryTerms() throws IOException {
        var marker = "_Avoid_: ";
        var terms = Files.readAllLines(Path.of("GLOSSARY.md")).stream()
                .filter(line -> line.startsWith(marker))
                .flatMap(line -> Arrays.stream(line.substring(marker.length()).split(",")))
                .map(term -> withoutWordBreaks(term.strip()))
                .collect(Collectors.toSet());
        assertThat(terms).as("avoided terms read from GLOSSARY.md").isNotEmpty();
        return terms;
    }

    private static String nameIn(String declaration) {
        return declaration.substring(declaration.lastIndexOf(' ') + 1);
    }

    /** Gives "vet staff", {@code vetStaff}, {@code VetStaff} and {@code VET_STAFF} the same form. */
    private static String withoutWordBreaks(String name) {
        return name.replaceAll("[ _-]", "").toLowerCase(Locale.ROOT);
    }

    /**
     * Each endpoint path in a string of a test, wherever it starts in it, with the name of its file. One after an HTTP
     * method, such as {@code GET /api/v1/clinics}, names the endpoint and sends no request.
     */
    private static Stream<Map.Entry<String, String>> pathsWrittenInTests() throws IOException {
        var literal = Pattern.compile("\"(?:[^\"\\\\]|\\\\.)*\"");
        var path = Pattern.compile("(?<![A-Z] )" + API_PREFIX + "/[^\"'\\s]*");
        return javaSourceLines().stream()
                .filter(line -> line.path().startsWith(Path.of("src", "test")))
                .flatMap(line -> literal.matcher(line.text())
                        .results()
                        .flatMap(found -> path.matcher(found.group()).results())
                        .map(found -> Map.entry(
                                found.group(), line.path().getFileName().toString())));
    }

    /** The strings in the class file, where the compiler has joined constants such as {@code STAFF + "/{id}"}. */
    private static Set<String> compiledStringsOf(Class<?> type) throws IOException {
        try (var classFile = type.getResourceAsStream(type.getSimpleName() + ".class")) {
            var strings = new HashSet<String>();
            for (var entry : ClassFile.of().parse(classFile.readAllBytes()).constantPool()) {
                if (entry instanceof StringEntry string) {
                    strings.add(string.stringValue());
                }
            }
            return strings;
        }
    }

    private static ArchCondition<JavaMethod> stopAtTheFirstFailure() {
        return new ArchCondition<>("stop at the first failure") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                var threshold = method.getAnnotationOfType(RepeatedTest.class).failureThreshold();
                events.add(new SimpleConditionEvent(
                        method, threshold == 1, method.getFullName() + " has the failureThreshold " + threshold));
            }
        };
    }

    private static List<SourceLine> javaSourceLines() throws IOException {
        try (var sources = Files.walk(Path.of("src"))) {
            return sources.filter(path -> path.toString().endsWith(".java"))
                    .flatMap(CodeConventionsTest::linesOf)
                    .toList();
        }
    }

    private static Stream<SourceLine> linesOf(Path source) {
        List<String> lines;
        try {
            lines = Files.readAllLines(source);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return IntStream.range(0, lines.size()).mapToObj(index -> new SourceLine(source, index + 1, lines.get(index)));
    }

    /** One line of a source file, shown as {@code path:line} so a failure points at it. */
    private record SourceLine(Path path, int number, String text) {
        @Override
        public String toString() {
            return path + ":" + number;
        }
    }

    /** Looks through the type arguments too, so {@code List<WeightTier>} counts as holding a {@code WeightTier}. */
    private static ArchCondition<JavaField> holdNoJpaEntityOrEmbeddable() {
        return new ArchCondition<>("hold no JPA entity or embeddable") {
            @Override
            public void check(JavaField field, ConditionEvents events) {
                for (var type : field.getType().getAllInvolvedRawTypes()) {
                    if (type.isAnnotatedWith(Entity.class) || type.isAnnotatedWith(Embeddable.class)) {
                        events.add(SimpleConditionEvent.violated(
                                field, field.getFullName() + " holds " + type.getName() + ": map it to a DTO record"));
                    }
                }
            }
        };
    }

    private static ArchCondition<JavaClass> haveNoMethodNamedAfterTheirVersionField() {
        return new ArchCondition<>("have no method named after their @Version field") {
            @Override
            public void check(JavaClass entity, ConditionEvents events) {
                for (var field : entity.getFields()) {
                    if (!field.isAnnotatedWith(Version.class)) {
                        continue;
                    }
                    for (var method : entity.getMethods()) {
                        if (method.getName().equals(field.getName())) {
                            events.add(SimpleConditionEvent.violated(
                                    method, method.getFullName() + " is named after the @Version field"));
                        }
                    }
                }
            }
        };
    }

    private static ArchCondition<JavaMethod> beMappedUnder(String prefix) {
        return new ArchCondition<>("be mapped under " + prefix) {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                var classMapping = AnnotatedElementUtils.findMergedAnnotation(
                        method.getOwner().reflect(), RequestMapping.class);
                var methodMapping = AnnotatedElementUtils.findMergedAnnotation(method.reflect(), RequestMapping.class);
                for (var classPath : pathsOf(classMapping)) {
                    for (var methodPath : pathsOf(methodMapping)) {
                        var path = classPath + methodPath;
                        var underPrefix = path.equals(prefix) || path.startsWith(prefix + "/");
                        events.add(new SimpleConditionEvent(
                                method, underPrefix, method.getFullName() + " is mapped to " + path));
                    }
                }
            }
        };
    }

    /** The methods of the application's controllers that answer requests. */
    private static Stream<JavaMethod> endpoints() {
        return CLASSES.stream()
                .filter(type -> type.isAnnotatedWith(RestController.class))
                .filter(type -> !type.getPackageName().startsWith("vn.phsms.support"))
                .flatMap(type -> type.getMethods().stream())
                .filter(method -> AnnotatedElementUtils.hasAnnotation(method.reflect(), RequestMapping.class));
    }

    private static boolean needsNoAccessToken(JavaMethod endpoint) {
        return CONTROLLERS_WITHOUT_ACCESS_TOKEN.contains(endpoint.getOwner().getSimpleName());
    }

    /** The {@link PreAuthorize} expression of the endpoint or its controller, or null when neither has one. */
    private static String accessRuleOf(JavaMethod endpoint) {
        var rule = AnnotatedElementUtils.findMergedAnnotation(endpoint.reflect(), PreAuthorize.class);
        if (rule == null) {
            rule = AnnotatedElementUtils.findMergedAnnotation(
                    endpoint.getOwner().reflect(), PreAuthorize.class);
        }
        return rule == null ? null : rule.value();
    }

    private static Stream<EndpointAccess> accessTo(JavaMethod endpoint) {
        var classMapping =
                AnnotatedElementUtils.findMergedAnnotation(endpoint.getOwner().reflect(), RequestMapping.class);
        var methodMapping = AnnotatedElementUtils.findMergedAnnotation(endpoint.reflect(), RequestMapping.class);
        var access =
                needsNoAccessToken(endpoint) ? "everyone, without an access token" : accessBy(accessRuleOf(endpoint));
        var found = new ArrayList<EndpointAccess>();
        for (var classPath : pathsOf(classMapping)) {
            for (var methodPath : pathsOf(methodMapping)) {
                for (var httpMethod : methodMapping.method()) {
                    found.add(new EndpointAccess(classPath + methodPath, httpMethod.name(), access));
                }
            }
        }
        return found.stream();
    }

    /** Who a {@link PreAuthorize} expression lets in, with the roles in the order {@link Role} declares them. */
    private static String accessBy(String rule) {
        if (rule == null || rule.equals("isAuthenticated()")) {
            return "everyone signed in";
        }
        assertThat(rule).as("An access rule this test can list").matches("has(Any)?Role\\('\\w+'(, '\\w+')*\\)");
        var roles = Pattern.compile("'(\\w+)'")
                .matcher(rule)
                .results()
                .map(role -> Role.valueOf(role.group(1)))
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(Role.class)));
        return roles.stream().map(Role::name).collect(Collectors.joining(", "));
    }

    /** Who may call one endpoint. */
    private record EndpointAccess(String path, String httpMethod, String access) {

        /** The endpoint, such as {@code GET /api/v1/clinics}. */
        String endpoint() {
            return httpMethod + " " + path;
        }

        String line() {
            return "%-6s %-72s %s".formatted(httpMethod, path, access);
        }
    }

    private static Iterable<String> pathsOf(RequestMapping mapping) {
        if (mapping == null || mapping.path().length == 0) {
            return List.of("");
        }
        return Arrays.asList(mapping.path());
    }
}
