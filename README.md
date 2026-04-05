# Workshop Demo API

A Spring Boot 3 + Kotlin REST API for managing workshop jobs, vehicles, outlets, and users.  
It uses PostgreSQL for persistence, Flyway for schema migrations, JWT for authentication, and RabbitMQ for event-driven messaging.

---

## Tech stack

| Layer | Technology |
|---|---|
| Language | Kotlin 2.1 / JVM 21 |
| Framework | Spring Boot 3.4 |
| Database | PostgreSQL 16 (via Docker) |
| Migrations | Flyway |
| Messaging | RabbitMQ 3.13 (via Docker) |
| Auth | JWT (HS256, 24 h expiry) |
| External stub | WireMock 3.5 (via Docker) |

---

## Getting started

### 1. Start infrastructure

```bash
docker compose up -d
```

This starts:
- **PostgreSQL** on `localhost:5432` — database `workshop_db`
- **RabbitMQ** on `localhost:5672` — management UI at <http://localhost:15672> (guest / guest, or workshop_user / workshop_pass)
- **WireMock** on `localhost:8090` — stubs the external outlet service

### 2. Run the application

```bash
./gradlew bootRun
```

The API is available at `http://localhost:8080/api`.

### 3. Run tests

```bash
# All tests (unit + integration + system)
./gradlew test

# By layer
./gradlew test --tests "com.workshop.demo.unit.*"
./gradlew test --tests "com.workshop.demo.integration.*"
./gradlew test --tests "com.workshop.demo.system.*"
```

Tests are fully self-contained — Testcontainers spins up PostgreSQL, RabbitMQ, and WireMock automatically.

---

## Authentication

All endpoints except `/api/auth/**` require a JWT Bearer token.

### Register a user

```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Alice Admin",
    "username": "alice",
    "password": "secret123",
    "role": "ADMIN"
  }'
```

Roles: `ADMIN`, `TECHNICIAN`, `RECEPTIONIST`.

**Response:**
```json
{ "token": "<jwt>" }
```

### Log in

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username": "alice", "password": "secret123"}'
```

Use the returned `token` as `Authorization: Bearer <token>` on all subsequent requests.

> `DELETE` endpoints require `ROLE_ADMIN`. All other endpoints require any authenticated user.

---

## API reference

### Vehicles

A vehicle is identified by its **FIN** (VIN — 17 characters), which is the client-assigned primary key.

| Method | Path | Description | Auth |
|--------|------|-------------|------|
| `GET` | `/api/vehicles` | List all vehicles | any |
| `GET` | `/api/vehicles/{fin}` | Get vehicle by FIN | any |
| `POST` | `/api/vehicles` | Create vehicle | any |
| `PUT` | `/api/vehicles/{fin}` | Replace vehicle | any |
| `DELETE` | `/api/vehicles/{fin}` | Delete vehicle | ADMIN |

**Create / update body:**
```json
{
  "fin": "WVWZZZ1JZ3W386752",
  "licensePlate": "AB-123-CD",
  "color": "White",
  "brand": "Volkswagen",
  "model": "Golf",
  "year": 2023,
  "mileage": 0
}
```

`fin` and `licensePlate` are required. All other fields are optional.  
For `PUT`, the `fin` in the URL takes precedence — the body `fin` is ignored.

---

### Jobs

A job links a vehicle to an outlet and optionally a technician. It tracks status through its lifecycle.

| Method | Path | Description | Auth |
|--------|------|-------------|------|
| `GET` | `/api/jobs` | List all jobs | any |
| `GET` | `/api/jobs/{id}` | Get job by ID | any |
| `GET` | `/api/jobs/outlet/{outletId}` | List jobs for an outlet | any |
| `GET` | `/api/jobs/vehicle/{fin}` | List jobs for a vehicle | any |
| `POST` | `/api/jobs` | Create job | any |
| `PATCH` | `/api/jobs/{id}` | Update job status / assigned user | any |
| `POST` | `/api/jobs/{id}/block` | Block job (requires outlet membership or ADMIN) | any |
| `POST` | `/api/jobs/{id}/unblock` | Unblock job (blocker or ADMIN) | any |
| `DELETE` | `/api/jobs/{id}` | Delete job | ADMIN |

**Create body:**
```json
{
  "outletId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "vehicleFin": "WVWZZZ1JZ3W386752",
  "userId": "optional-technician-uuid",
  "status": "PENDING"
}
```

`outletId` and `vehicleFin` are required. On creation the app fetches outlet details from the external outlet service (WireMock in local/test) and persists the outlet locally if not already present.

**Update body** (all fields optional):
```json
{
  "status": "IN_PROGRESS",
  "userId": "optional-technician-uuid"
}
```

**Job status transitions:**

```
PENDING → ACCEPTED → IN_PROGRESS → COMPLETED
                                 → CANCELLED
         (any status) → BLOCKED → (previous status, via unblock)
         (any status) → CLOSED  (outlet disabled — terminal, cannot be changed)
```

A notification is sent to the configured webhook (`app.notification.url`) when a job reaches `COMPLETED` or `CANCELLED`.

**Block body:**
```json
{ "reason": "Waiting for spare parts" }
```

**Authorization rules for block/unblock:**

- **Block:** any authenticated user whose outlet matches the job's outlet, or any `ADMIN`.
- **Unblock:** the user who originally blocked the job, or any `ADMIN` (including global admins with no outlet).

---

### Outlets

Outlets are created automatically when jobs are created. They can also be queried directly.

| Method | Path | Description | Auth |
|--------|------|-------------|------|
| `GET` | `/api/outlets` | List all outlets | any |
| `GET` | `/api/outlets/{outletId}` | Get outlet by external ID | any |

**Response:**
```json
{
  "outletId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "name": "Workshop Berlin",
  "country": "DE",
  "disabled": false
}
```

Outlets can be disabled via RabbitMQ events — see [Messaging](#messaging) below.

When an outlet is disabled:
- `POST /api/jobs` with that outlet returns `400 Bad Request`.
- All existing jobs for that outlet are automatically moved to `CLOSED` status.

---

### Users

| Method | Path | Description | Auth |
|--------|------|-------------|------|
| `GET` | `/api/users` | List all users | any |
| `GET` | `/api/users/{id}` | Get user by ID | any |
| `POST` | `/api/users` | Create user | any |
| `PATCH` | `/api/users/{id}` | Update user name, role, or outlet | any |
| `DELETE` | `/api/users/{id}` | Delete user | ADMIN |

**Create body:**
```json
{
  "name": "Bob Technician",
  "username": "bob",
  "password": "secret123",
  "role": "TECHNICIAN",
  "outletId": "optional-outlet-uuid"
}
```

**Update body** (all fields optional):
```json
{
  "name": "Bob Senior",
  "role": "ADMIN",
  "outletId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"
}
```

---

## Messaging

The application publishes and consumes events over RabbitMQ.

### Exchanges and queues

| Exchange | Routing key | Queue | Direction | Description |
|----------|-------------|-------|-----------|-------------|
| `workshop.jobs` | `job.blocked` | `workshop.jobs.blocked` | outbound | Published when a job is blocked |
| `workshop.jobs` | `job.unblocked` | `workshop.jobs.unblocked` | outbound | Published when a job is unblocked |
| `workshop.outlets` | `outlet.disable` | `workshop.outlets.disable` | inbound | Disables a single outlet by ID |
| `workshop.outlets` | `outlet.disable.country` | `workshop.outlets.disable-by-country` | inbound | Disables all outlets for a country |

### Inbound event payloads

**Disable a single outlet:**
```json
{ "outletId": "3fa85f64-5717-4562-b3fc-2c963f66afa6" }
```

**Disable all outlets for a country:**
```json
{ "country": "DE" }
```

You can publish events from the **RabbitMQ Management UI** at <http://localhost:15672>:  
**Exchanges → `workshop.outlets` → Publish message**, set the routing key and paste the payload.

Or use the demo scripts — see [`demo/README.md`](demo/README.md).

---

## Project structure

```
src/main/kotlin/com/workshop/demo/
├── controller/        REST endpoints (no business logic)
├── service/           Business logic and transaction boundaries
├── repository/        Spring Data JPA interfaces
├── entity/            JPA entities (AppUserEntity, VehicleEntity, JobEntity, OutletEntity, JobActivityEntity)
├── dto/               Request/Response DTOs with mapper extension functions
├── security/          JWT filter chain (JwtAuthFilter, JwtService, UserDetailsServiceImpl)
├── config/            SecurityConfig, RabbitMQConfig, OutletServiceProperties
└── exception/         GlobalExceptionHandler — RFC 9457 ProblemDetail responses

src/main/resources/
├── application.yml
└── db/migration/      Flyway SQL migrations (V1–V5)

src/test/kotlin/com/workshop/demo/
├── unit/service/      Pure unit tests (MockK, no Spring context)
├── integration/       Full Spring context + real DB via Testcontainers, MockMvc
└── system/            Full server + real DB + WireMock, RestAssured

demo/
├── outlet-events.sh   End-to-end RabbitMQ demo script
└── README.md          Demo usage guide
```

---

## Configuration reference

All settings live in `src/main/resources/application.yml`.

| Property | Default | Description |
|----------|---------|-------------|
| `server.port` | `8080` | HTTP port |
| `spring.datasource.url` | `jdbc:postgresql://localhost:5432/workshop_db` | Database URL |
| `spring.rabbitmq.host` | `localhost` | RabbitMQ host |
| `spring.rabbitmq.port` | `5672` | RabbitMQ AMQP port |
| `app.jwt.secret` | *(base64 key)* | HS256 signing secret — **change in production** |
| `app.jwt.expiration` | `86400000` | Token TTL in milliseconds (24 h) |
| `app.notification.url` | `http://localhost:8090/notify` | Webhook for job completion/cancellation notifications |
| `app.outlet-service.url` | `http://localhost:8090` | External outlet service base URL (WireMock locally) |
