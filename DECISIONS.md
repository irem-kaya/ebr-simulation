# Design decisions

## Liquibase owns the schema, Hibernate does not

All tables are created through Liquibase changelogs. `spring.jpa.hibernate.ddl-auto` is `none`. That keeps schema history reviewable and matches the GAMP-style idea that configuration and structure should be controlled, not generated silently at runtime.

## Audit log immutability is enforced in PostgreSQL

`audit_log` is append-only. A trigger raises an exception on `UPDATE` or `DELETE`. Application code can still make mistakes; a database trigger is the hard stop that proves the trail cannot be rewritten even with raw SQL.

## JWT access token only (no refresh token in phase 1)

Login returns a single HMAC-signed access token. Phase 1 only needs authenticated API calls for a demo. A refresh-token flow would add storage and revocation complexity without helping the ALCOA+ story.

## Demo users are seeded at startup with BCrypt

Roles come from Liquibase. Users are created by `DemoDataInitializer` using Spring's `BCryptPasswordEncoder`. That guarantees the stored hashes match the encoder the login path uses, instead of pasting a hand-made hash into SQL.

## Recipe approval is a QA-only state change

Create/edit of drafts is allowed for SUPERVISOR and QA. Approval is restricted both in `SecurityFilterChain` (`hasRole("QA")`) and again in `RecipeService`. Approved recipes cannot be updated. That is the master-data analogue of "do not silently change the instruction set after it was released."

## Server timestamps, never client timestamps

`ServerClock` supplies `Instant.now()` for `created_at`, `approved_at`, and audit `occurred_at`. Request bodies do not accept timestamps. That is the contemporaneous part of ALCOA+ for this phase.

## Ports 5433 and 8081

The host already uses 5432 and 8080. Docker maps PostgreSQL `5432` inside the container to `5433` on the host. Spring Boot listens on `8081`. README and Swagger URLs use the same ports so a clone-and-run does not collide.

## Spring Boot 3.x, not Boot 4

Project rules pin Java 21 and Spring Boot 3.x. Spring Initializr currently offers Boot 4 only, so the POM is written by hand against Boot 3.4.5.

## Package by feature

Code is grouped as `auth`, `recipe`, `audit`, plus empty packages for `batch`, `measurement`, `deviation`, `signature`, and `release`. Controllers stay thin; services own rules; DTOs are separate from JPA entities.

## Testcontainers proves the audit trigger

Unit tests cover login audit, recipe create/approve, QA-only approval, and the "approved cannot be edited" rule. The integration test talks to a real PostgreSQL with Liquibase applied and asserts that SQL `UPDATE`/`DELETE` on `audit_log` fail. That is stronger evidence than mocking a repository.

## Electronic signatures are out of scope for phase 1

Approval currently records who approved and when, plus an audit row. Re-entering a password for signature meaning (`PERFORMED` / `REVIEWED` / `APPROVED`) is deferred to the signature feature so phase 1 stays focused on auth, recipes, and the audit trail.
