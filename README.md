# Pet Clinic Backend

Backend REST API of the Pet Health System: one Spring Boot application (Java 25, Maven Wrapper) split into modules with Spring Modulith, on PostgreSQL. Domain terms are in [GLOSSARY.md](GLOSSARY.md), decisions in [docs/adr/](docs/adr/), and contribution rules in [CONTRIBUTING.md](CONTRIBUTING.md).

## Project structure

Each module is one top-level package and owns one PostgreSQL schema (ADR 0004). Other modules may use only its facade and public DTOs in the module's root package; its sub-packages are internal. A module's package appears with the first feature that needs it.

```text
src/main/java/vn/phsms/
├── PhsmsApplication.java
├── shared/          # problem details, correlation ids, clock, jobs pool and ShedLock, current actor, photo storage
├── auth/            # Sign-Ins, access and refresh tokens, security configuration
├── clinics/         # Clinics, Opening Hours, Closure Days, Slot Capacity
├── staff/           # Admins, Veterinarians, Customer Service Staff, the first Admin
├── customers/       # Customers, Customer Accounts, Pets
├── catalog/         # Service Categories, Services, Weight Tiers, Medicines, Vaccines, automatic billing
├── scheduling/      # Time Slots, Appointments, the No-Show job
├── visits/          # Visits, Medical Records, Prescriptions, Vaccinations, Anesthesia Consents, Surgeries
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

Install JDK 25 and Docker. Copy `.env.example` to `.env` and replace every value. To try the API without Firebase and PayOS, `node scripts/new-env.mjs .env` makes a new `.env` with random values instead; only staff can sign in then.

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

The API listens on port 8080 and serves its OpenAPI document at [/v3/api-docs](http://localhost:8080/v3/api-docs). To try it out in the browser, open [Swagger UI](http://localhost:8080/swagger-ui/index.html), send `POST /api/v1/auth/staff/sign-in`, and paste the access token under **Authorize**. The browser keeps the token until you log out there. nginx on the server does not pass Swagger UI on, so it is reached only locally. Readiness is on the management port, at [http://localhost:8081/actuator/health/readiness](http://localhost:8081/actuator/health/readiness). The MinIO console is at [http://localhost:9001](http://localhost:9001). Logs are JSON, and each line of a request carries its `correlationId`.

On its first start the API creates the first Admin from `PHSMS_FIRST_ADMIN_USERNAME` and `PHSMS_FIRST_ADMIN_PASSWORD`; once an Admin exists those settings are ignored. When the Admin's password is forgotten or stolen, set `PHSMS_ADMIN_RECOVERY_PASSWORD` in `.env` to a new one of 8 to 128 characters and run `docker compose up -d api` (`docker compose restart` does not read `.env` again). The Admin signs in with it, every Sign-In from before ends, and the log names the Admin's username. Another start with the same recovery password changes nothing; remove the setting after the next sign-in. Staff sign in with `POST /api/v1/auth/staff/sign-in` and send the returned access token as `Authorization: Bearer <token>`. Customers verify their phone number in the mobile app with Firebase Phone Auth and exchange the Firebase ID token for the same kind of access token with `POST /api/v1/auth/customers/sign-in`. Every endpoint except those of `/api/v1/auth`, the OpenAPI document and Swagger UI, the PayOS webhook, and liveness and readiness needs a token.

An access token expires after 15 minutes. Each app stays signed in by exchanging its refresh token, which lasts 30 days, for a new access token and the next refresh token ([ADR 0006](docs/adr/0006-refresh-tokens-in-a-cookie-for-the-web-app.md)):

- The web app calls `POST /api/v1/auth/staff/refresh` without a body. The browser holds the refresh token in a cookie and sends it along, so the web app must run on the same site as the API. No script can read the cookie.
- The mobile app gets `refreshToken` in the response, keeps it in the device's secure storage, and sends it in the body of `POST /api/v1/auth/customers/refresh`.

To sign out of the device, the web app calls `POST /api/v1/auth/staff/sign-out`, which removes the cookie, and the mobile app sends its refresh token in the body of `POST /api/v1/auth/customers/sign-out`, after it unregistered the device. Neither needs an access token, and both answer 204 whether or not the refresh token still works. The app then forgets its access token, which works until it expires. When an Admin resets a staff member's password or deactivates them, all their Sign-Ins end. Every staff member, the Admin too, changes their own password with `POST /api/v1/staff/me/change-password`, which ends their Sign-Ins as well: the web app then asks them to sign in again.

After 10 wrong passwords for one username from one address within 15 minutes, or 50 from all addresses together, signing in with that username answers 429 `too-many-password-attempts`, also with the right password. This lasts until 15 minutes after the first of them, until the password is replaced, or until the API restarts. Changing one's own password has the same limit but a count of its own, so a staff member who is still signed in can always replace a password that others are guessing. Each refused sign-in is logged with its address. On the server, nginx answers 429 `too-many-requests` to an address that sends more than 5 requests a second to `/api/v1/auth`, after a burst of 30.

When a refresh answers `invalid-refresh-token`, the person signs in again. A refresh token works once, and again for 30 seconds; using it later than that ends all Sign-Ins of that person, so an app always stores the newest one.

The apps upload and read photos, of Pets and of signed Anesthesia Consents, directly in object storage, through URLs the API signs. Another S3-compatible storage than MinIO is set with the `PHSMS_STORAGE_*` variables in [application.yaml](src/main/resources/application.yaml). Its bucket stays private and exists before the API starts. For the staff web app it needs a CORS rule that allows `GET` and `PUT` with the `Content-Type` header from the web app's origin; MinIO allows every origin by default.

Bank transfers go through a payment channel of [PayOS](https://my.payos.vn), set with the `PHSMS_PAYOS_*` variables. PayOS confirms them at `POST /api/v1/payos-webhooks`: register that URL, at the public address of the API, as the webhook of the channel. PayOS has no sandbox, so a link created with real keys takes real money.

## Deploy to Oracle Cloud

One Ubuntu server runs everything: nginx terminates HTTPS, serves the staff web app and passes `/api` to the API, and a second name leads to the photos in MinIO. In Git Bash or another Bash, with Node.js installed, run:

```sh
bash scripts/deploy-oracle.sh
```

The wizard leads through the Oracle account, the server, its domain names, Firebase and PayOS, and installs the rest over SSH. It deploys `main` as it is on GitHub. Run it again to change a setting: it keeps what is already in place. The secrets are only in `~/pet-clinic-backend/.env` on the server. Keep a copy of that file somewhere safe: without `PHSMS_HASH_PEPPER`, no staff password works. To recover the Admin there, add `PHSMS_ADMIN_RECOVERY_PASSWORD='<new password>'` to the file with an editor, without `'` or `\` in the password, run `docker compose up -d api` in `~/pet-clinic-backend`, sign in, then remove the line and run the command again.

To bring the server to the newest `main` of this repository and of the staff web app, use the address the wizard ends with:

```sh
ssh -i ~/.ssh/phsms_oracle ubuntu@<address> 'bash pet-clinic-backend/deploy/deploy.sh'
```

[docker-compose.production.yml](docker-compose.production.yml) holds what differs from the local stack, and [deploy/nginx/phsms.conf](deploy/nginx/phsms.conf) the nginx configuration. Nothing backs up the database or the photos yet, so do not enter real data before that exists.

## Verify

Docker must be running: tests start PostgreSQL and MinIO in Testcontainers.

```powershell
.\mvnw.cmd clean verify
```

On macOS or Linux, run `./mvnw clean verify`. `verify` also checks formatting (fix it with `.\mvnw.cmd spotless:apply`), checks module boundaries, and writes a coverage report to `target/site/jacoco/index.html`.
