# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

```bash
# Start the database
docker compose up -d

# Run the application
./gradlew bootRun

# Run all tests
./gradlew test

# Run only unit tests
./gradlew test --tests "com.workshop.demo.unit.*"

# Run only integration tests
./gradlew test --tests "com.workshop.demo.integration.*"

# Run only system tests
./gradlew test --tests "com.workshop.demo.system.*"

# Run a single test class
./gradlew test --tests "com.workshop.demo.unit.service.VehicleServiceTest"

# Build without tests
./gradlew build -x test
```

## Architecture

**Request flow:** `Controller → Service → Repository`

All layers are in `src/main/kotlin/com/workshop/demo/`:

| Package | Purpose |
|---|---|
| `controller/` | REST endpoints, no business logic |
| `service/` | Business logic, transaction boundary |
| `repository/` | Spring Data JPA interfaces |
| `entity/` | JPA entities (`AppUser`, `Vehicle`, `Job`, `Outlet`) |
| `dto/` | Request/Response DTOs with mapper extension functions (`fun Entity.toResponse()`) |
| `security/` | JWT filter chain (`JwtAuthFilter`, `JwtService`, `UserDetailsServiceImpl`) |
| `config/` | `SecurityConfig` — filter chain, password encoder, auth manager |
| `exception/` | `GlobalExceptionHandler` returns RFC 9457 `ProblemDetail` |

### Domain model

- **Vehicle** — primary key is `fin` (VIN, 17-char string). Client-assigned ID.
- **Job** — links a `Vehicle` to an `Outlet` and optionally a `AppUser` (technician). Tracks `acceptanceDate`, `lastModification`, `status` (`JobStatus` enum).
- **Outlet** — workshop location.
- **AppUser** — has a `UserRole` (`ADMIN`, `TECHNICIAN`, `RECEPTIONIST`) and belongs to an `Outlet`.

### External notification

`NotificationClient` calls `app.notification.url` (a webhook) via Spring `RestClient` whenever a job transitions to `COMPLETED` or `CANCELLED`. Failures are swallowed (best-effort). This is the seam used for WireMock in system tests.

### Security

JWT Bearer token. Public endpoints: `POST /api/auth/login`, `POST /api/auth/register`.  
`DELETE` on any resource requires `ROLE_ADMIN`. All other endpoints require any authenticated user.  
`@EnableMethodSecurity` is active for `@PreAuthorize` use on individual methods.

### Database / migrations

PostgreSQL via Docker Compose. Schema managed by Flyway (`src/main/resources/db/migration/`). JPA is set to `ddl-auto: validate` — the DB must exist before the app starts. Run `docker compose up -d` first.

## Test structure

| Package | Type | Tools |
|---|---|---|
| `unit/service/` | Pure unit — no Spring context | MockK |
| `integration/` | Full Spring context + real DB, MockMvc | Testcontainers (PostgreSQL), `@WithMockUser`, `@Transactional` rollback |
| `system/` | Full running server + real DB + external stub | Testcontainers, RestAssured, WireMock |

**Integration tests** extend `AbstractIntegrationTest` which is `@Transactional` — all DB changes are rolled back after each test.

**System tests** extend `AbstractSystemTest` which:
- Spins up PostgreSQL and WireMock in a shared companion object (started once per JVM).
- Creates an `admin`/`admin123` user via `POST /api/auth/register` in `@BeforeAll` (silently ignores conflicts from previous test class runs).
- Exposes `obtainAdminToken()` helper for RestAssured calls.
- WireMock server is available as `wireMockServer` — reset in `@BeforeEach` within each test class.

## Key conventions

- Entity classes are plain `class` (not `data class`) with `kotlin("plugin.allopen")` making `@Entity` classes open for Hibernate proxies.
- DTOs use `@field:NotBlank` / `@field:Size` prefix so Bean Validation targets the backing field.
- `VehicleRequest.fin` is used for `POST /api/vehicles`; for `PUT /api/vehicles/{fin}` the path variable takes precedence and `fin` in the body is ignored by the service.
- `UserService` is a dependency of `AuthService` to avoid circular wiring — do not inject `AuthService` into `UserService`.
