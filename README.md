# EBR Simulation

[![CI](https://github.com/irem-kaya/ebr-simulation/actions/workflows/ci.yml/badge.svg)](https://github.com/irem-kaya/ebr-simulation/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-blue)
![Spring Boot 3.4](https://img.shields.io/badge/Spring%20Boot-3.4-green)
![PostgreSQL 16](https://img.shields.io/badge/PostgreSQL-16-blue)

Portfolio project that simulates how a Manufacturing Execution System (MES) can replace a paper batch record for a tablet manufacturing process.

This is a **simulation** inspired by GMP, ALCOA+, GAMP 5 and 21 CFR Part 11 concepts. It is **not** a validated system and is **not** claimed to be regulatory-compliant.

Phase 1 covers authentication, master recipes, and an append-only audit log. Phase 2 adds batch execution with immutable measurements, and phase 3 adds automatic deviations. Phase 4 adds electronic signatures and phase 5 adds batch release and rejection.

## Stack

- Java 21
- Spring Boot 3.4
- PostgreSQL 16
- Liquibase
- Spring Security with JWT
- Testcontainers for integration tests

## Prerequisites

- JDK 21
- Docker Desktop (for PostgreSQL and for Testcontainers)
- Maven is **not** required; use the Maven Wrapper (`.\mvnw.cmd` on Windows PowerShell)

Host ports **5432** and **8080** are assumed to be in use. This project uses:

| Service | Port |
| --- | --- |
| PostgreSQL (Docker host mapping) | **5433** |
| Spring Boot API | **8081** |
| Swagger UI | http://localhost:8081/swagger-ui.html |

## Demo users

All demo passwords are `Demo123!`.

| Username | Role | Typical use |
| --- | --- | --- |
| `operator1` | OPERATOR | Read recipes, execute batch steps, correct measurements |
| `supervisor1` | SUPERVISOR | Create and edit draft recipes, create batches, execute steps |
| `qa1` | QA | Create, edit drafts, approve recipes, review batches, close deviations |

Users and the sample recipe **Paracetamol 500 mg Tablet** (6 steps, status `DRAFT`) are seeded on first startup.

## Start the database

From the project root in PowerShell:

```powershell
docker compose up -d
```

Wait until the `ebr-postgres` container is healthy.

## Run tests

```powershell
.\mvnw.cmd test
```

The audit-log integration test starts PostgreSQL via Testcontainers (Docker must be running).

## Start the application

```powershell
.\mvnw.cmd spring-boot:run
```

API base URL: `http://localhost:8081`

OpenAPI / Swagger UI: [http://localhost:8081/swagger-ui.html](http://localhost:8081/swagger-ui.html)

## Example: login and list recipes (PowerShell)

```powershell
$login = Invoke-RestMethod -Method Post -Uri http://localhost:8081/api/auth/login `
  -ContentType "application/json" `
  -Body '{"username":"qa1","password":"Demo123!"}'

$token = $login.accessToken

Invoke-RestMethod -Uri http://localhost:8081/api/recipes `
  -Headers @{ Authorization = "Bearer $token" }
```

Approve the seeded recipe as QA:

```powershell
$recipeId = (Invoke-RestMethod -Uri http://localhost:8081/api/recipes -Headers @{ Authorization = "Bearer $token" })[0].id

Invoke-RestMethod -Method Post -Uri "http://localhost:8081/api/recipes/$recipeId/approve" `
  -Headers @{ Authorization = "Bearer $token" }
```

## Main endpoints

| Method | Path | Roles |
| --- | --- | --- |
| POST | `/api/auth/login` | Public |
| GET | `/api/recipes` | OPERATOR, SUPERVISOR, QA |
| GET | `/api/recipes/{id}` | OPERATOR, SUPERVISOR, QA |
| POST | `/api/recipes` | SUPERVISOR, QA |
| PUT | `/api/recipes/{id}` | SUPERVISOR, QA (draft only) |
| POST | `/api/recipes/{id}/approve` | QA |
| POST | `/api/batches` | SUPERVISOR |
| GET | `/api/batches`, `/api/batches/{id}` | OPERATOR, SUPERVISOR, QA |
| POST | `/api/batches/{id}/steps/{n}/complete` | OPERATOR, SUPERVISOR |
| POST | `/api/batches/{id}/steps/{n}/measurements/{mid}/correct` | OPERATOR, SUPERVISOR |
| GET | `/api/batches/{id}/deviations` | OPERATOR, SUPERVISOR, QA |
| POST | `/api/batches/{id}/deviations/{did}/close` | QA |
| POST | `/api/batches/{id}/signatures` | OPERATOR, SUPERVISOR, QA (the meaning decides) |
| GET | `/api/batches/{id}/signatures/verify` | OPERATOR, SUPERVISOR, QA |
| POST | `/api/batches/{id}/deviations/{did}/signatures` | OPERATOR, SUPERVISOR, QA (the meaning decides) |
| GET | `/api/batches/{id}/deviations/{did}/signatures/verify` | OPERATOR, SUPERVISOR, QA |
| POST | `/api/batches/{id}/release` | QA |
| POST | `/api/batches/{id}/reject` | QA |

## Batch execution (phase 2) and deviations (phase 3)

A SUPERVISOR creates a batch from an **approved** recipe. OPERATOR or SUPERVISOR complete the steps in order. For steps that require a measurement, the value is evaluated on the server against the recipe limits (`WITHIN_LIMITS` / `OUT_OF_LIMITS`). QA reviews but does not execute.

- Measurements are immutable (Hibernate `@Immutable` and a PostgreSQL trigger). A correction is a **new** row that references the original and needs a reason. A measurement can be corrected only once; correct the latest one instead.
- An `OUT_OF_LIMITS` measurement automatically opens a **deviation** in the same transaction. Correcting the measurement does not close it.
- Only QA can close a deviation, with a mandatory comment. A closed deviation cannot be changed or deleted (database trigger).
- When the last step is completed, the batch moves to `PENDING_REVIEW`. Release and rejection are described under phases 4 and 5.

Example (PowerShell, after approving the recipe):

```powershell
function Login($u) {
  $r = Invoke-RestMethod -Method Post -Uri http://localhost:8081/api/auth/login -ContentType "application/json" -Body (@{username=$u;password="Demo123!"} | ConvertTo-Json)
  @{ Authorization = "Bearer $($r.accessToken)" }
}
$sup = Login "supervisor1"; $op = Login "operator1"; $qa = Login "qa1"

$body = @{ recipeId = $recipeId; lotNumber = "LOT-2026-001" } | ConvertTo-Json
$batch = Invoke-RestMethod -Method Post -Uri http://localhost:8081/api/batches -Headers $sup -ContentType "application/json" -Body $body
$base = "http://localhost:8081/api/batches/$($batch.id)"

# in-limits and out-of-limits values (limits: step 1 = 498-502 g, step 2 = 10-15 min)
Invoke-RestMethod -Method Post -Uri "$base/steps/1/complete" -Headers $op -ContentType "application/json" -Body '{"measuredValue":500}'
Invoke-RestMethod -Method Post -Uri "$base/steps/2/complete" -Headers $op -ContentType "application/json" -Body '{"measuredValue":20}'

# the out-of-limits value opened a deviation; QA closes it
$dev = (Invoke-RestMethod -Uri "$base/deviations" -Headers $op)[0].id
Invoke-RestMethod -Method Post -Uri "$base/deviations/$dev/close" -Headers $qa -ContentType "application/json" -Body '{"comment":"Investigated, no product impact"}'
```

## Electronic signatures (phase 4) and release (phase 5)

A batch in `PENDING_REVIEW` and a **closed** deviation can be signed. A signature stores the signer, the meaning, the server time and a SHA-256 hash of the record content.

| Meaning | Allowed roles | Requires first |
| --- | --- | --- |
| `PREPARED` | OPERATOR, SUPERVISOR | nothing |
| `REVIEWED` | SUPERVISOR | `PREPARED` |
| `APPROVED` | QA | `REVIEWED` |

- **Re-authentication:** the request body carries the password. A wrong password returns 403. It is never stored or logged.
- **Segregation of duties:** one user cannot sign a record twice and a meaning cannot be signed twice (service check plus unique constraints).
- **Append-only:** the `signatures` table rejects UPDATE and DELETE (trigger). Every signature is audited.
- **Chain rule:** the hash covers lot, recipe id, step records and all measurements including corrections (not the batch status). A correction after a signature makes the next signature fail (409) and `verify` report `intact: false`.
- **Release:** QA releases a `PENDING_REVIEW` batch only if it has all three signatures, the chain is intact and there are no open deviations. QA can instead reject it with a mandatory reason. Both need the password and are audited.

```powershell
Invoke-RestMethod -Method Post -Uri "$base/signatures" -Headers $op  -ContentType "application/json" -Body '{"meaning":"PREPARED","password":"Demo123!"}'
Invoke-RestMethod -Method Post -Uri "$base/signatures" -Headers $sup -ContentType "application/json" -Body '{"meaning":"REVIEWED","password":"Demo123!"}'
Invoke-RestMethod -Method Post -Uri "$base/signatures" -Headers $qa  -ContentType "application/json" -Body '{"meaning":"APPROVED","password":"Demo123!"}'
Invoke-RestMethod -Uri "$base/signatures/verify" -Headers $qa
Invoke-RestMethod -Method Post -Uri "$base/release" -Headers $qa -ContentType "application/json" -Body '{"password":"Demo123!"}'
```
## Known limitations

- An operator can correct their own measurement without a second person approving it.
- The person who created a recipe can also approve it (no segregation of duties).
- The QA-only rule for closing deviations is enforced in `SecurityConfig` and is not covered by an automated test yet.
- Failed re-authentication attempts are not rate-limited.
- The QA-only rules for signatures, release and reject in `SecurityConfig` are not covered by an automated test (the service-level rules are).
- The batch hash covers the recipe by id only, not its content.

Phases 1-5 are complete; the items above are known simplifications of this simulation.

## Documentation

Validation-style documents (simulation only, not a validated system):

- [URS](docs/URS.md): what the system must do
- [Risk assessment](docs/RISK_ASSESSMENT.md): FMEA-style risk register and accepted risks
- [Traceability matrix](docs/TRACEABILITY_MATRIX.md): requirements linked to implementation, tests and open gaps

## Design notes

See [DECISIONS.md](DECISIONS.md) for why key technical choices were made.
