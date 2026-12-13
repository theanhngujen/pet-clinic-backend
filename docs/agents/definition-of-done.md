# Definition of done

Record the following evidence under the ticket. Keep triage Status separate from Delivery.

- [ ] Acceptance criteria and business rules pass through their relevant public boundaries.
- [ ] Changed operations conform to OpenAPI. Verify changed migrations on a fresh database and on upgrade.
- [ ] Exercise changed constraints, tenant isolation, permissions and module dependencies.
- [ ] Run the relevant unit and integration tests and Maven verification (`.\mvnw.cmd verify` on Windows or `./mvnw verify` on Unix). Record commands and results.
- [ ] Complete the applicable CI gates and compare the diff with both the ticket and the [coding standards](coding-standards.md).
- [ ] Update documentation and traceability. Record unavailable checks or remaining blockers. Set Delivery to done when all applicable conditions pass.

## Approved backend decisions

### Q70

**Ticket completion.** Check acceptance criteria, business rules, contract changes, migration and constraints, relevant unit/integration/architecture tests, tenant isolation and authorization. Run Maven verify, review against standards and specification, synchronize docs and traceability and resolve in-scope blockers before marking done. AGENTS.md and CLAUDE.md point to the same project guidance.
