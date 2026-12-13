# Backend coding standards

Consult the [architecture](../design/01-architecture.md) and [module ownership rules](../design/02-domain-modules.md) when introducing a dependency.

## Approved backend decisions

### Q61

**Java conventions.** Use stable Java 25 features, constructor injection and immutable records where appropriate. Use sealed types for finite outcomes and Optional for meaningful optional returns. Keep domain state encapsulated, prefer composition, minimize Lombok, duplicate business logic and speculative abstractions. Use English for code and technical docs and Vietnamese for conversations with the developer.

### Q62

**Use case structure.** Name use cases for the business action. Give complex orchestration its own class and group simple queries with the same responsibility. Place code next to its feature.

### Q63

**Interfaces and injection.** Introduce an interface at a real boundary: provider adapter, module API, or repository port where independence matters. Use concrete classes for cohesive internal behavior and inject dependencies through constructors.

### Q64

**HTTP representation.** Return the resource directly, or items and nextCursor for a collection. Map domain failures to RFC 9457 Problem Details in the web adapter with stable code, requestId and applicable ruleId. Use 400 syntax, 401 session, 403 permission, 404 missing or hidden tenant resource, 409 conflict, 412 stale version, 422 rule, 428 missing If-Match, 429 rate limit and 500 unexpected failure.
