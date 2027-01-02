# Contributing

How code gets into this repository. Domain vocabulary is in [GLOSSARY.md](GLOSSARY.md) and architecture decisions are in [docs/adr/](docs/adr/).

## Branches and pushing

`main` must always build green.

| Change | Where it goes |
|---|---|
| `feat`, `fix` | A branch and a pull request |
| `refactor`, `perf` that touch `src/main` | A branch and a pull request |
| `docs`, `chore`, `test`, `ci`, `build`, and `refactor` outside `src/main` | Pushed directly to `main` |

- Name branches `<type>/<short-description>`, for example `feat/book-appointment` or `fix/invoice-total`. Don't put the issue number in the branch name.
- Before pushing directly to `main`, run `.\mvnw.cmd spotless:apply` and `.\mvnw.cmd verify` locally. When only Markdown files changed, `scripts/run-tests.sh CodeConventionsTest` is enough: it checks the terms of GLOSSARY.md and needs no Docker. CI runs after the push. If `main` goes red, fixing it comes before anything else.
- On your own branch you may `git push --force-with-lease` after a rebase. Never force-push `main`.
- Branch commits can be messy: pull requests are squash-merged.
- A branch may start from another unmerged branch; its pull request then targets that branch. Once the parent is squash-merged, GitHub retargets the child to `main` and reports add/add conflicts on every file the child changed. Merge `main` into the child and resolve each such conflict to the child's version, which already contains the parent's. Rebasing with `git rebase --onto main <parent branch>` and force-pushing with lease also works when you do it by hand.
- Never commit secrets such as `.env`. The gitleaks job in CI fails the build if one slips in.
- There are no git hooks. CI is the final check.

## Commit messages

Use [Conventional Commits](https://www.conventionalcommits.org/), in English:

```text
<type>(<scope>): <imperative summary, at most 72 characters>

<optional body>

Refs #14
```

- Types: `feat`, `fix`, `refactor`, `perf`, `test`, `docs`, `chore`, `build`, `ci`.
- Scope is the module name (`auth`, `clinics`, `staff`, `customers`, `catalog`, `scheduling`, `visits`, `billing`, `notifications`, `reporting`). Leave it out for cross-cutting changes.
- End the message with `Refs #N`, or `Closes #N` when the commit finishes the issue.
- Example: `feat(scheduling): refuse an Appointment when its Time Slot is full`.

## Pull requests

- Only squash merge is enabled. The pull request title becomes the commit on `main`, so it must follow the commit message format. The pr-title job in CI checks it, and that a scope's module has at least a third of the changed module files.
- Branches are deleted automatically after merge.
- Write the description in the `/pr` skill's format: the smallest visual that shows the change, before and after evidence that it works, and whether the change is easy or hard to reverse.
- Include `Closes #N` so the issue closes on merge.
- Run `verify` once, after the fixes of the code review are in. Until then run the test classes of what changed.
- No review approval is required while the project has one developer.

## Code conventions

### Formatting and static checks

- Spotless with Palantir Java Format: 4-space indent, 120-column lines. `verify` fails on unformatted code. `spotless:apply` fixes it.
- `.editorconfig` keeps IDEs consistent with the formatter.
- The compiler runs with `-Xlint:all -Werror`, so every warning fails the build.
- PMD fails `verify` on the rules in `config/pmd/ruleset.xml`, such as an exception thrown from a `catch` block without the caught one as its cause. Suppress a finding only with `@SuppressWarnings("PMD.<Rule>")` and a comment giving the reason.
- The Spring Modulith verification test fails the build when a module reaches into another module's internals or modules form a cycle (ADR 0004).

### Naming

- Classes and variables use the English terms in GLOSSARY.md, for example `Appointment`, `Visit`, `CustomerServiceStaff`. Never use a term listed under _Avoid_ as a name for that entry's concept; the same word may name another concept, as "edit" does for an unpaid Invoice.
- REST paths are lowercase, plural, kebab-case, under `/api/v1`, for example `/api/v1/service-categories`.
- JSON fields are camelCase.
- Database identifiers are snake_case. Table names are singular, inside the owning module's schema, for example `scheduling.appointment`.
- Flyway migrations use a timestamp version, for example `V20261218093000__create_appointment.sql`, so parallel branches never collide. A new one is later than every migration on `main`; the migration order job in CI checks it. A migration on `main` is not edited, since the application then no longer starts on a database that ran it. The exception is a decision to create all databases anew, such as before the first deployment.

### Java

- No Lombok. DTOs are Java records, mapped by hand. After changing a response type, read how it is documented in `target/api-docs.json`, which `ServeApiDocumentationTest` writes.
- The OpenAPI document is written for apps to generate their clients from. A component marked with `@Nullable` is documented as one that may be null. A record nested in a DTO has a name no other DTO has, since the document keeps one type of each name. An operation is named after its controller and method, so renaming either renames it in the clients.
- A new kind of record kept with a Visit follows Surgery in every layer: `Surgery`, `SurgeryRepository`, `SurgeryService`, `SurgeryController` and `SurgeryResponse`, tested by `StartSurgeryTest` and `FinishSurgeryTest`. Read these first, and other records only for what a Surgery lacks: `VaccinationService` adds a Service to the Visit, `MicrochipImplantService` adds the one an Admin chose for the whole chain, and `AnesthesiaConsentService` keeps a photo. Another record billed as a Service an Admin chooses is a new `BilledRecord`: its migration adds the value to the check constraint of `catalog.automatic_billing` and inserts its row.
- JPA entities have no public setters. State changes go through business methods such as `cancel()` or `markPaid()`, which enforce the rules.
- `open-in-view` is off, so a lazy collection read after the service returns fails with `LazyInitializationException`. Load the collections a response shows with `@EntityGraph` on the repository method, as `ClinicRepository` does. A query that locks a row loads no collection: read it after the lock, in the same transaction, so it includes what was added during the wait, as `VisitService.addAddendum` does.
- Every endpoint has a `@PreAuthorize`. `docs/endpoint-access.txt` lists who may call each one, and `CodeConventionsTest` compares it with the code: an endpoint that opens or closes to a role changes that file in the same pull request.
- `src/main/resources/openapi/endpoint-refusals.txt` lists the error codes of each endpoint, except those that any endpoint may answer, such as `validation-failed`. A test that meets a code not listed for its endpoint fails and prints the line to add. Add by hand a code that no test meets there, such as `firebase-unavailable`, and `concurrent-modification` where the body carries no `version`: no test fails without that line. Remove a line by hand when its endpoint no longer answers the code.
- The OpenAPI document lists the statuses of each endpoint from that list, from `error-codes.txt` beside it, which gives each code its status and the one sentence its example shows, and from the `@PreAuthorize` and parameters of the endpoint. A new code gets a line there. An endpoint that answers another success than 200 says so with `@ResponseStatus`, also when it returns a `ResponseEntity`. Nothing is explained, not even a status: no `@Operation` or `@ApiResponse` on a controller.
- The Javadoc of an entity, service or facade method names the error codes it throws itself, and links to the methods it calls for theirs, as `HealthCertificateService.issue` does. A rule too is stated only in the class that enforces it: a Javadoc elsewhere links to the method that does. A comment in a migration describes the schema, not a domain rule, since a migration on `main` is not edited.
- Use constructor injection with `final` fields. Never use field `@Autowired`.
- A broken business rule throws a domain exception carrying an error code, such as `slot-full`. One `@RestControllerAdvice` maps those exceptions to the shared problem-details response.
- Veterinarians and Customer Service Staff reach only their own Clinic's records. A record of another Clinic, looked up by its id, answers the same `<record>-not-found` (404) as an unknown id. A path under `/api/v1/clinics/{id}` of another Clinic answers `not-your-clinic` (403). A Pet's history is the exception: staff of every Clinic read it.
- Admins read the records of every Clinic, active or not, as its staff see them, and change none of them. Only a Clinic's list of Veterinarians and its list of vaccination calls are closed to them: they have the staff list and the report of Next Due Dates. A read of a Clinic's records checks `ClinicsFacade.requireReadableBy` for a path under the Clinic, which also answers `clinic-not-found`, and `Actor.mayReadRecordsOf` for a record looked up by its id. A change to them checks the staff member's own Clinic, as `Actor.requireClinic` does. Customers and Pets belong to no Clinic, so the roles of the endpoint alone decide which staff read and change them.
- Request bodies refuse unknown fields and values of another type. Annotate a body that an external service defines, such as a webhook, with `@JsonIgnoreProperties(ignoreUnknown = true)`, so a field the service adds later does not break it.
- A number in a request body, other than `version`, has an upper bound (`@Max` or `@Digits`), so what is calculated from it never overflows. A price takes `PriceLimit.MAX_VND`.
- A controller takes a cookie as `@CookieValue Cookie` and reads its value itself. Spring URL-decodes one taken as a `String`, so a malformed cookie such as `%zz` answers 500 and its value reaches the log.
- Optional text that is blank counts as left out: the entity stores it through `OptionalText.strippedOrNull`.
- Never swallow exceptions. Facades never return `null`: return `Optional` or throw.
- An edit of a main entity carries the `version` the client last read. The entity compares it with its own and throws `ConcurrentModificationException` when it is outdated; the service saves with `saveAndFlush` so the response carries the new version. Two saves that race reach the same `concurrent-modification` code through the shared advice. An edit sets fields to values the client chose, such as editing a Clinic or moving a staff member to another Clinic; a state change whose result does not depend on what the client read, such as deactivating or resetting a password, carries no `version`.
- A change another module makes in reply travels as a domain event (ADR 0004): a record in the publishing module's root package, such as `VisitCompleted`, received with `@ApplicationModuleListener`. The listener runs on another thread after the publishing transaction commits. It may receive the same event twice: `FailedEventRetry` publishes a failed one again every minute, and a start of the application publishes those a stop cut off. A second delivery changes nothing, as in `AppointmentService.completeAfterVisit`.
- A listener that changes all records of something finds only those committed before it runs. A slow request that may save one later holds the publishing record unchanged while it saves, as `SignInService.startForStaffMember` does.
- A scheduled job reads and changes its own module's records on the jobs connection pool: it takes its repositories from the `@JobsDatabase JpaRepositoryFactory` and opens its transaction with the `@JobsDatabase PlatformTransactionManager`, as `NoShowJob` does. It reads another module through that module's facade (ADR 0004), which uses the application pool, before it opens its own transaction. A migration grants `phs_jobs` what the job reads and writes. Every job runs at a `fixedRate`, which gives each run its own thread, so a slow job holds up no other. It first runs after `phs.jobs.initial-delay`, under a `@SchedulerLock`, and a second run changes nothing.
- Call an external service, such as Firebase or PayOS, with no transaction open, so a slow one keeps no database connection busy: read in one transaction, call, then record the result in another, as `NotificationDelivery` does. A listener that calls one takes `@ApplicationModuleListener(propagation = Propagation.NOT_SUPPORTED)`, as `InvoiceReadyListener` does.
- Expose an entity's `@Version` under another name, such as `savedVersion()`: Spring Data calls a method named after the field to tell new entities from saved ones.
- A change of a rule, of a GLOSSARY.md definition or of what a class or service is used for also updates every comment it makes untrue, in files the change does not touch too. Search for the words of the rule or of the earlier use, such as "Pet photos" once other photos are stored too, and read the Javadoc of the class named after the term.

### Tests

- Test through the REST API against PostgreSQL and object storage (MinIO) in Testcontainers. Fake only PayOS, the Firebase token verifier, the push sender, and the clock.
- A migration that computes values for records that exist already, such as one with an `update`, is the exception: every other test migrates an empty database, so none shows what it does to them. Test it on a database of its own with `DatabaseBeforeMigration`, as `KeepServicesOfEarlierVaccinationsTest` does. A new column with a constant default needs no such test.
- Every fake of an external service starts each call with `ExternalCall.refuseInsideTransaction()`. A service that tests run for real has no fake, so its class in the application does it, as `PhotoStorage.contains` does.
- Name test classes after a behaviour, for example `BookAppointmentTest`.
- Name test methods as snake_case sentences in glossary terms, for example `refuses_appointment_when_time_slot_is_full`.
- Separate each test into given, when, and then sections, with one `// when` in each test. When `@BeforeEach` sets up everything a test needs, it starts at `// when`.
- Shared helpers: `src/test/java/com/phs/support/ApiTest.java` signs in Admins, staff members and Customers, makes unique phone numbers and checks refusals, with `expectRefused` for a code and `expectInvalid` for the field of a `validation-failed`; each module's `<Module>Api.java`, such as `CustomersApi`, holds its shared requests and the paths of its endpoints. An endpoint's path is written in one test file only; other tests use that file's request or constant.
- Test classes run in several processes at once (`surefire.forkCount` in `pom.xml`), each with one application, one fake clock, one MinIO and one PostgreSQL database that is never reset, so classes that share a process share its database. Create data with unique values and assert on what the test itself created, never on totals. For behaviour across a restart, use `ApiTest.startAnotherInstance`; it runs on the real clock, so sign in to it with `ApiTest.signedInTo`.
- What a domain event's listener changes lands after the response. Wait for it with Awaitility, as `SchedulingApi.awaitAppointmentState` does.
- A test publishes a domain event itself only to deliver it late or twice. Another test reaches the same listener through the endpoint that publishes the event, so what the event carries is tested too.
- The fake clock stands still until a test sets or advances it. Code that looks for records older than now, such as Modulith choosing the failed events to publish again, finds none until the clock moves. An access token expires 15 minutes after sign-in on that clock, so a client signed in before the test advances it further answers 401: sign in again after the move. Records made at the same instant are listed in random order: advance the clock between two records whose order a test asserts.
- A test of a date or a time gives the record's other times another value, such as an Invoice issued the day before it was paid, or a decision made a minute after its Visit started: advance the clock between them. When they are equal, the test also passes for code that reads the wrong one.
- Scheduled jobs never run by themselves in a test: move the clock, then run one with `ApiTest.runJob`. It handles the records of every test class that shares the database, so assert on your own.
- A lock or other guard against a race has a test that sends the racing requests with `ApiTest.atOnce`, under `@RepeatedTest(value = 5, failureThreshold = 1)`. Choose the race in this order:
  1. The result shows only after a listener ran: race the change against itself, as `RemoveServicePerformedTest` does. Once it reaches the count below, the lock is covered: keep any other race as it is, and name its count in the pull request.
  2. Otherwise race more records at once until it reaches that count, as `MarkNoShowsTest` does.
  3. No response can show the race: say so in the pull request.
- `scripts/measure-guard.sh` (Git Bash) takes the guard out in a copy, and the test must fail in at least 14 of 20 runs: five repeats then miss a lost guard in 0.2% of builds. Take out only the call the change adds, such as `lockAtClinicOf`. A lock that other code shares, such as the `@Lock` of a repository method, also guards the other side of the race.
- A test of what stays refused or unchanged passes before the change too. `scripts/measure-guard.sh` shows that it would notice: take out the condition it watches over, and it must fail in the one run it gets.
- A test of one constraint sends a value that breaks only that constraint: 4001 letters for a maximum length, since 4001 spaces are refused as blank already.
- No coverage threshold. Every acceptance criterion of a ticket has at least one test. JaCoCo produces a report for reference only.
- `scripts/run-tests.sh CreateStaffMemberTest,EditPetTest` (Git Bash) formats the code, runs these test classes and `CodeConventionsTest`, and prints the files it formatted, failures and totals; without arguments it runs `verify`. From PowerShell, quote the property: `.\mvnw.cmd test '-Dtest=CreateStaffMemberTest'`. A class's result is in `target/surefire-reports/<package>.<test class>.txt`.
- The application's log during a test goes to `target/surefire-reports/<test class>-output.txt` as ECS JSON, not to the console. When a request answers 500, search that file for `"error":{"type"` to find the exception.

### Logging

- Use SLF4J. Production logs are JSON.
- Never log phone numbers, tokens, passwords, Medical Record content, or payment data. Log ids instead.
- Database errors quote the values that broke a constraint, such as `Key (phone_number)=(+84…)`. Recognise an expected violation with `DatabaseConstraint` and map it to a domain exception, and keep its message and the values out of logs and problem details.
- Every request carries a correlation id that appears on each of its log lines.
