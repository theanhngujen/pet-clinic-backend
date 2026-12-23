# Pet Clinic Backend

Backend REST API of the Pet Health System: one Spring Boot application (Java 25, Maven Wrapper) split into modules with Spring Modulith, on PostgreSQL. Domain terms are in [GLOSSARY.md](GLOSSARY.md), decisions in [docs/adr/](docs/adr/), and contribution rules in [CONTRIBUTING.md](CONTRIBUTING.md).

## Project structure

Each module is one top-level package and owns one PostgreSQL schema (ADR 0004). Other modules may use only its facade and public DTOs in the module's root package; its sub-packages are internal. A module's package appears with the first feature that needs it.

```text
src/main/java/vn/phsms/
├── PhsmsApplication.java
├── shared/          # problem details, correlation ids, clock, jobs pool and ShedLock, current actor
├── auth/            # sign-in, access tokens, security configuration
├── clinics/         # Clinics, Opening Hours, Closure Days, Slot Capacity
├── staff/           # Admins, Veterinarians, Customer Service Staff, the first Admin
├── customers/       # Customers, Customer Accounts, Pets
├── catalog/         # Service Categories, Services, Weight Tiers, Medicines, Vaccines
├── scheduling/      # Time Slots, Appointments, the No-Show job
├── visits/          # Visits, Medical Records, Prescriptions, Vaccinations
├── billing/         # Invoices, payments, Refunds, PayOS
├── notifications/   # devices, reminder jobs, push delivery
└── reporting/       # read-only Admin reports
src/main/resources/
├── application.yaml
└── db/migration/    # Flyway migrations, run by the owner role
src/test/java/vn/phsms/
└── support/ApiTest.java   # base for tests: the app on Testcontainers PostgreSQL and MinIO, driven over HTTP
```

Inside a module, put HTTP controllers in its `controller` package. Mirror the module layout under `src/test/java`.

## Run locally

Install JDK 25 and Docker. Copy `.env.example` to `.env` and replace every value.

To run the whole stack (API, PostgreSQL and MinIO) in containers:

```powershell
docker compose up --build
```

To run the API from the Maven Wrapper instead, start only the services, then pass the database passwords, the hash pepper, the signing key, the Firebase project id and service account, the MinIO user and password, the PayOS settings, and (on first start) the first Admin from `.env`:

```powershell
docker compose up -d postgres minio minio-bucket
$env:PHSMS_DB_OWNER_PASSWORD = '...'; $env:PHSMS_DB_APP_PASSWORD = '...'; $env:PHSMS_DB_JOBS_PASSWORD = '...'
$env:PHSMS_HASH_PEPPER = '...'; $env:PHSMS_JWT_SIGNING_JWK = '{...}'; $env:PHSMS_FIREBASE_PROJECT_ID = '...'
$env:PHSMS_FIREBASE_SERVICE_ACCOUNT = '{...}'
$env:PHSMS_STORAGE_ACCESS_KEY = '...'; $env:PHSMS_STORAGE_SECRET_KEY = '...'
$env:PHSMS_PAYOS_CLIENT_ID = '...'; $env:PHSMS_PAYOS_API_KEY = '...'; $env:PHSMS_PAYOS_CHECKSUM_KEY = '...'
$env:PHSMS_PAYOS_RETURN_URL = 'http://localhost:5173/'
$env:PHSMS_FIRST_ADMIN_USERNAME = 'admin'; $env:PHSMS_FIRST_ADMIN_PASSWORD = '...'
.\mvnw.cmd spring-boot:run
```

On macOS or Linux, export the same variables and run `./mvnw spring-boot:run`.

The API listens on port 8080 and serves its OpenAPI document at [/v3/api-docs](http://localhost:8080/v3/api-docs). Readiness is on the management port, at [http://localhost:8081/actuator/health/readiness](http://localhost:8081/actuator/health/readiness). The MinIO console is at [http://localhost:9001](http://localhost:9001). Logs are JSON, and each line of a request carries its `correlationId`.

On its first start the API creates the first Admin from `PHSMS_FIRST_ADMIN_USERNAME` and `PHSMS_FIRST_ADMIN_PASSWORD`; once an Admin exists those settings are ignored. Staff sign in with `POST /api/v1/auth/staff/sign-in` and send the returned access token as `Authorization: Bearer <token>`; it expires after 15 minutes. Customers verify their phone number in the mobile app with Firebase Phone Auth and exchange the Firebase ID token for the same kind of access token with `POST /api/v1/auth/customers/sign-in`. Every other endpoint except the OpenAPI document and the PayOS webhook needs a token.

The apps upload and read Pet photos directly in object storage, through URLs the API signs. Another S3-compatible storage than MinIO is set with the `PHSMS_STORAGE_*` variables in [application.yaml](src/main/resources/application.yaml). Its bucket stays private and exists before the API starts. For the staff web app it needs a CORS rule that allows `GET` and `PUT` with the `Content-Type` header from the web app's origin; MinIO allows every origin by default.

Bank transfers go through a payment channel of [PayOS](https://my.payos.vn), set with the `PHSMS_PAYOS_*` variables. PayOS confirms them at `POST /api/v1/payos-webhooks`: register that URL, at the public address of the API, as the webhook of the channel. PayOS has no sandbox, so a link created with real keys takes real money.

## Verify

Docker must be running: tests start PostgreSQL and MinIO in Testcontainers.

```powershell
.\mvnw.cmd clean verify
```

On macOS or Linux, run `./mvnw clean verify`. `verify` also checks formatting (fix it with `.\mvnw.cmd spotless:apply`), checks module boundaries, and writes a coverage report to `target/site/jacoco/index.html`.
