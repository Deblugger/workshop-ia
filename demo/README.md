# Demo Scripts

This folder contains end-to-end demo scripts that showcase the workshop API's **RabbitMQ event-driven features**.  
Each script starts the app in its current state, publishes a message to RabbitMQ, and verifies the side-effect through the REST API.

---

## Prerequisites

| Tool | Purpose |
|------|---------|
| `curl` | HTTP calls to the API and RabbitMQ Management API |
| `jq` | JSON parsing in the shell |
| `uuidgen` | Generate random outlet IDs (pre-installed on macOS/most Linux) |

The application must be running locally with the Docker-composed database and RabbitMQ:

```bash
# from the project root
docker compose up -d
./gradlew bootRun
```

RabbitMQ Management UI is available at <http://localhost:15672> (guest / guest).

---

## outlet-events.sh — Outlet disable via RabbitMQ

Publishes events to the `workshop.outlets` exchange and verifies that the app's
`OutletEventListener` reacts by setting `disabled = true` on the affected outlets.

### Case 1 — Disable a single outlet by ID

Publishes one `outlet.disable` event with a specific `outletId`.  
The listener updates only that outlet.

```bash
./demo/outlet-events.sh single
```

**What happens step by step:**

1. Registers `admin` / `admin123` (silently skipped if the user already exists).
2. Obtains a JWT token.
3. Creates a shared vehicle (`DEMO0000000000001`).
4. Creates a job whose `outletId` is a fresh random UUID — this triggers the app to fetch the outlet
   from the WireMock stub and persist it locally with `country = DE`.
5. Shows the outlet via `GET /api/outlets/{outletId}` — `disabled: false`.
6. Publishes to RabbitMQ:
   ```json
   { "outletId": "<uuid>" }
   ```
   routing key: `outlet.disable`
7. Polls `GET /api/outlets/{outletId}` every second until `disabled: true` (max 10 s).
8. Prints the final outlet state — the job created in step 4 will have moved to `CLOSED` status.

---

### Case 2 — Disable all outlets for a country

Publishes one `outlet.disable.country` event with a `country` code.  
The listener disables **all** outlets that match, in a single transaction.

```bash
./demo/outlet-events.sh country
```

**What happens step by step:**

1–3. Same auth and vehicle setup as Case 1.
4. Creates **three** jobs with different random `outletId` values — all outlets get
   `country = DE` from the WireMock stub.
5. Shows all three outlets — `disabled: false`.
6. Publishes to RabbitMQ:
   ```json
   { "country": "DE" }
   ```
   routing key: `outlet.disable.country`
7. Polls each outlet every second until all three show `disabled: true`.
8. Prints the final state for each outlet — all jobs across the three outlets will have moved to `CLOSED` status.

---

## RabbitMQ exchanges and queues

| Exchange | Routing key | Queue | Listener method |
|----------|-------------|-------|-----------------|
| `workshop.outlets` | `outlet.disable` | `workshop.outlets.disable` | `handleDisableOutlet` |
| `workshop.outlets` | `outlet.disable.country` | `workshop.outlets.disable-by-country` | `handleDisableOutletsByCountry` |

You can also trigger events manually from the **RabbitMQ Management UI**:

1. Open <http://localhost:15672> → **Exchanges** → `workshop.outlets` → **Publish message**.
2. Set the routing key and paste the JSON payload.
3. Watch the app logs or call `GET /api/outlets/{outletId}` to confirm the change.
