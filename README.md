# Pet Clinic Backend

Spring Boot starter for the Pet Health System. It uses Java 25 and the Maven Wrapper. The starter serves the Actuator health endpoint and requires no database or environment variables.

## Project structure

```text
src/main/java/vn/phsms/
├── PhsmsApplication.java
├── auth/
│   └── controller/
├── organization/
│   └── controller/
└── staff/
src/main/resources/application.yaml
src/test/java/vn/phsms/
```

Add code under the feature that owns it. Put HTTP controllers in that feature's `controller` package and mirror the feature layout under `src/test/java`.

## Run locally

Install JDK 25 and run the Maven Wrapper from PowerShell.

```powershell
.\mvnw.cmd spring-boot:run
```

On macOS or Linux, run `./mvnw spring-boot:run`. The application listens on port 8080, with [readiness on port 8081](http://localhost:8081/actuator/health/readiness).

To build and run the API in a container, use `docker compose up --build`.

## Verify

Run `./mvnw.cmd clean verify` in PowerShell or `./mvnw clean verify` on macOS or Linux.
