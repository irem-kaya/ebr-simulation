# EBR Simulation

Portfolio project that simulates how a Manufacturing Execution System (MES) can replace a paper batch record for a tablet manufacturing process.

This is a **simulation** inspired by GMP, ALCOA+, GAMP 5 and 21 CFR Part 11 concepts. It is **not** a validated system and is **not** claimed to be regulatory-compliant.

Phase 1 covers authentication, master recipes, and an append-only audit log. Batch execution is not included yet.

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
| `operator1` | OPERATOR | Read recipes |
| `supervisor1` | SUPERVISOR | Create and edit draft recipes |
| `qa1` | QA | Create, edit drafts, and approve recipes |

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

## Design notes

See [DECISIONS.md](DECISIONS.md) for why key technical choices were made.
