# Modular monolith with Spring Modulith, one schema per module, no cross-schema foreign keys

The backend is one deployable Spring Boot application split into ten modules (auth, clinics, staff, customers, catalog, scheduling, visits, billing, notifications, reporting), one top-level package each, sharing one PostgreSQL database. Each module owns one Postgres schema and is the only writer to it; references to another module's records hold only the id, with no foreign keys across schemas, and cross-module integrity is checked through the other module's facade at write time. Other modules may call only the facade and public DTOs in a module's root package; its controller, service, repository, entity and dto sub-packages are internal. Spring Modulith verifies these rules in a test. Calls that need an answer go through the facade; side effects travel as domain events published through Spring Modulith's persisted event registry, so they survive failures and retry.

We chose this over microservices because one clinic chain and a small team gain nothing from network calls, distributed transactions and extra operations. We chose it over a plain layered monolith with shared tables because enforced boundaries keep modules extractable and stop the codebase from becoming one tangle.

## Consequences

- Deleting or deactivating a record that other modules reference is never cascaded by the database; modules must keep inactive records instead of deleting them.
- Reports that join across modules run as read-only SQL in the reporting module under the report role, the one place allowed to read other schemas.
