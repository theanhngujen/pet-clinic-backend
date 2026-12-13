# Pet Clinic Backend

Spring Boot modular monolith for the Pet Health System. The backend uses Java 25, PostgreSQL 17, Flyway, and a contract-first REST API. The identity module provides working examples of registration, verification, sign-in, and session management.

## Project structure

```text
src/main/java/vn/phsms/
├── PhsmsApplication.java
├── identity/internal/
│   ├── web/                HTTP adapters
│   ├── registration/       Account registration use case
│   ├── signin/             Sign-in use case
│   ├── otp/                Verification challenges and limits
│   ├── session/            Session use cases, aggregate, and persistence
│   └── user/               Account aggregate and persistence
├── audit/                  Audit trail
├── infra/                  Shared job infrastructure
├── messaging/              Provider port and local adapter
└── shared/                 Shared types and HTTP problem handling
src/main/resources/
├── db/migration/           Flyway migrations by module
└── openapi/openapi.yaml    REST API contract
src/test/java/vn/phsms/     Unit, architecture, and integration tests
docs/                       Requirements, system design, and testing
```

For a reference implementation, start with the [HTTP adapter](src/main/java/vn/phsms/identity/internal/web/AuthController.java), the [sign-in use case](src/main/java/vn/phsms/identity/internal/signin/SignInService.java), and the [session aggregate](src/main/java/vn/phsms/identity/internal/session/AuthSession.java). [SignInIT](src/test/java/vn/phsms/identity/SignInIT.java) exercises the API through its HTTP boundary.

## Run locally

Install Docker with Compose. Copy `.env.example` to `.env` and fill in the values using the instructions in the template. Start the API and PostgreSQL, then check readiness.

```sh
docker compose up --build -d
curl http://localhost:8081/actuator/health/readiness
```

The API listens on `http://localhost:8080`. The management endpoint is exposed on loopback at port `8081`.

## Verify

Install JDK 25 and keep Docker running for the PostgreSQL integration tests. Run `./mvnw verify` on macOS or Linux, or `./mvnw.cmd verify` in PowerShell.

## Documentation

- [Software requirements (SRS)](docs/requirements/SRS.md) and [approved backend decisions](docs/requirements/backend-decisions.md)
- [Software design (SDS)](docs/design/SDS.md) and [architecture](docs/design/01-architecture.md)
- [Test plan (STP)](docs/testing/STP.md) and [test design (STD)](docs/testing/STD.md)
- [OpenAPI contract](src/main/resources/openapi/openapi.yaml) and [development workflow](docs/agents/development-workflow.md)
