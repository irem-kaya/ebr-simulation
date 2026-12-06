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

Code is grouped as `auth`, `recipe`, `audit`, with `batch`, `measurement` and `deviation` implemented, and empty packages for `signature` and `release`. Controllers stay thin; services own rules; DTOs are separate from JPA entities.

## Testcontainers proves the audit trigger

Unit tests cover login audit, recipe create/approve, QA-only approval, and the "approved cannot be edited" rule. The integration test talks to a real PostgreSQL with Liquibase applied and asserts that SQL `UPDATE`/`DELETE` on `audit_log` fail. That is stronger evidence than mocking a repository.

## Electronic signatures are out of scope for phase 1

Approval currently records who approved and when, plus an audit row. Re-entering a password for signature meaning (`PERFORMED` / `REVIEWED` / `APPROVED`) is deferred to the signature feature so phase 1 stays focused on auth, recipes, and the audit trail.

## Measurements are immutable; corrections are new rows

`measurements` rows cannot be updated or deleted: the entity is `@Immutable` and a PostgreSQL trigger raises an exception on `UPDATE`/`DELETE`. A correction is a new row that points to the original (`corrects_measurement_id`) and requires a reason, so the original value stays visible (ALCOA+ "Original", "Attributable"). A measurement can be corrected only once (409); the latest one is corrected instead, which keeps the chain linear.

## Limit evaluation happens on the server

`LimitEvaluator` decides `WITHIN_LIMITS` or `OUT_OF_LIMITS` from the recipe limits. The client sends only the measured value. An out-of-limits value is stored and flagged, not rejected, because a failed result is still a record that must exist.

## QA reviews batches but does not execute them

Only SUPERVISOR creates batches, and only OPERATOR and SUPERVISOR complete steps. QA has read access and closes deviations. Steps must be completed in order, and a step that requires a measurement cannot be completed without one.

## Deviations open automatically and close only by QA

An `OUT_OF_LIMITS` measurement opens a deviation in the same transaction as the measurement, so both are saved or neither is. One measurement can have only one deviation (unique constraint). Correcting a measurement does not close its deviation: an operator cannot clear their own out-of-limits result. Only QA closes it, with a mandatory comment. Opening and closing are written to the audit log.

## Deviations are protected in PostgreSQL

A trigger blocks deleting deviations, changing their opening fields, and modifying a closed deviation. This was verified against the real database. Unlike measurements, deviations are updated once (at closure), so they are not fully immutable.

## Open deviations do not block PENDING_REVIEW, but will block release

The last completed step moves the batch to `PENDING_REVIEW` even with open deviations, because blocking there would stall a finished batch and hide what QA needs to review. The release phase must refuse to release a batch with open deviations (`existsByBatchIdAndStatus` is already in place).

## Known gaps, input for the signature phase

- Corrections need no second-person approval.
- The recipe creator can approve their own recipe.
- The QA-only rule for closing deviations is enforced in `SecurityConfig` only and had no automated test at that point; it is now covered by `RoleAuthorizationTest`.