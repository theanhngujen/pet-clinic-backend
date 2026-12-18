# Pet Clinic Backend

Backend REST API of the Pet Health System: one Spring Boot application (Java 25, Maven Wrapper) split into modules with Spring Modulith, on PostgreSQL. Domain terms are in [GLOSSARY.md](GLOSSARY.md), decisions in [docs/adr/](docs/adr/), and contribution rules in [CONTRIBUTING.md](CONTRIBUTING.md).

## Project structure

Each module is one top-level package and owns one PostgreSQL schema (ADR 0004). Other modules may use only its facade and public DTOs in the module's root package; its sub-packages are internal. `shared`, `auth` and `staff` exist so far; the other modules below are planned and arrive with their features.

```text
src/main/java/vn/phsms/
├── PhsmsApplication.java
├── shared/          # problem details, correlation ids, clock, jobs pool and ShedLock, current actor
├── auth/            # sign-in, access tokens, security configuration
├── clinics/         # (planned) Clinics, Opening Hours, Closure Days, Slot Capacity
├── staff/           # Admins, Veterinarians, Customer Service Staff, the first Admin
├── customers/       # (planned) Customers, Customer Accounts, Pets
├── catalog/         # (planned) Service Categories, Services, Weight Tiers, Medicines, Vaccines
├── scheduling/      # (planned) Time Slots, Appointments, the No-Show job
├── visits/          # (planned) Visits, Medical Records, Prescriptions, Vaccinations
├── billing/         # (planned) Invoices, payments, Refunds, PayOS
├── notifications/   # (planned) devices, reminder jobs, push delivery
└── reporting/       # (planned) read-only Admin reports
src/main/resources/
├── application.yaml
└── db/migration/    # Flyway migrations, run by the owner role
src/test/java/vn/phsms/
└── support/ApiTest.java   # base for tests: the app on Testcontainers PostgreSQL, driven over HTTP
```

Inside a module, put HTTP controllers in its `controller` package. Mirror the module layout under `src/test/java`.

## Run locally

Install JDK 25 and Docker. Copy `.env.example` to `.env` and replace every value.

To run the whole stack (API, PostgreSQL and MinIO) in containers:

```powershell
docker compose up --build
```

To run the API from the Maven Wrapper instead, start only the services, then pass the database passwords, the hash pepper, the signing key and (on first start) the first Admin from `.env`:

```powershell
docker compose up -d postgres minio
$env:PHSMS_DB_OWNER_PASSWORD = '...'; $env:PHSMS_DB_APP_PASSWORD = '...'; $env:PHSMS_DB_JOBS_PASSWORD = '...'
$env:PHSMS_HASH_PEPPER = '...'; $env:PHSMS_JWT_SIGNING_JWK = '{...}'
$env:PHSMS_FIRST_ADMIN_USERNAME = 'admin'; $env:PHSMS_FIRST_ADMIN_PASSWORD = '...'
.\mvnw.cmd spring-boot:run
```

On macOS or Linux, export the same variables and run `./mvnw spring-boot:run`.

The API listens on port 8080 and serves its OpenAPI document at [/v3/api-docs](http://localhost:8080/v3/api-docs). Readiness is on the management port, at [http://localhost:8081/actuator/health/readiness](http://localhost:8081/actuator/health/readiness). The MinIO console is at [http://localhost:9001](http://localhost:9001). Logs are JSON, and each line of a request carries its `correlationId`.

On its first start the API creates the first Admin from `PHSMS_FIRST_ADMIN_USERNAME` and `PHSMS_FIRST_ADMIN_PASSWORD`; once an Admin exists those settings are ignored. Staff sign in with `POST /api/v1/auth/staff/sign-in` and send the returned access token as `Authorization: Bearer <token>`; it expires after 15 minutes. Every other endpoint except the OpenAPI document needs a token.

## Verify

Docker must be running: tests start PostgreSQL in Testcontainers.

```powershell
.\mvnw.cmd clean verify
```

On macOS or Linux, run `./mvnw clean verify`. `verify` also checks formatting (fix it with `.\mvnw.cmd spotless:apply`), checks module boundaries, and writes a coverage report to `target/site/jacoco/index.html`.
