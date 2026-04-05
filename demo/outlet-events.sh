#!/usr/bin/env bash
# outlet-events.sh
# Demonstrates two RabbitMQ outlet-disable scenarios:
#
#   Case 1 — disable a single outlet by ID
#     ./outlet-events.sh single
#
#   Case 2 — disable all outlets for a country
#     ./outlet-events.sh country
#
# Requirements: curl, jq, uuidgen

set -euo pipefail

CASE="${1:-single}"
API="http://localhost:8080/api"
RABBIT_API="http://localhost:15672/api"
RABBIT_USER="guest"
RABBIT_PASS="guest"
EXCHANGE="workshop.outlets"

# ── colours ──────────────────────────────────────────────────────────────────
GREEN='\033[0;32m'; YELLOW='\033[1;33m'; CYAN='\033[0;36m'; RESET='\033[0m'
step()  { echo -e "\n${CYAN}▶ $*${RESET}"; }
ok()    { echo -e "${GREEN}✔ $*${RESET}"; }
info()  { echo -e "${YELLOW}  $*${RESET}"; }
fail()  { echo -e "\n❌ $*"; exit 1; }

# ── helpers ───────────────────────────────────────────────────────────────────
publish_event() {
  local routing_key="$1"
  local payload="$2"
  curl -sf -X POST "$RABBIT_API/exchanges/%2F/$EXCHANGE/publish" \
    -u "$RABBIT_USER:$RABBIT_PASS" \
    -H "Content-Type: application/json" \
    -d "{
      \"routing_key\": \"$routing_key\",
      \"payload\": $(echo "$payload" | jq -Rc .),
      \"payload_encoding\": \"string\",
      \"properties\": {\"content_type\": \"application/json\", \"delivery_mode\": 2}
    }" > /dev/null
}

wait_until_disabled() {
  local outlet_id="$1"
  for i in $(seq 1 10); do
    sleep 1
    local state
    state=$(curl -sf "$API/outlets/$outlet_id" -H "Authorization: Bearer $TOKEN" | jq -r '.disabled')
    if [ "$state" = "true" ]; then
      ok "Outlet $outlet_id is now DISABLED (after ${i}s)"
      return 0
    fi
    info "attempt $i — still enabled, retrying..."
  done
  fail "Outlet $outlet_id was NOT disabled within 10 seconds — check the app logs."
}

# ── auth ──────────────────────────────────────────────────────────────────────
step "Registering admin user (ignored if already exists)"
curl -sf -X POST "$API/auth/register" \
  -H "Content-Type: application/json" \
  -d '{"name":"Admin","username":"admin","password":"admin123","role":"ADMIN"}' \
  > /dev/null || true

step "Obtaining JWT token"
TOKEN=$(curl -sf -X POST "$API/auth/login" \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}' | jq -r '.token')
ok "Token obtained"

# ── shared vehicle ────────────────────────────────────────────────────────────
VEHICLE_FIN="DEMO0000000000001"
step "Ensuring vehicle $VEHICLE_FIN exists"
curl -sf -X POST "$API/vehicles" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d "{\"fin\":\"$VEHICLE_FIN\",\"licensePlate\":\"DEMO-001\",\"brand\":\"Audi\"}" \
  > /dev/null || true
ok "Vehicle ready"

# ═════════════════════════════════════════════════════════════════════════════
# CASE 1 — disable a single outlet by ID
# ═════════════════════════════════════════════════════════════════════════════
if [ "$CASE" = "single" ]; then
  OUTLET_ID=$(uuidgen | tr '[:upper:]' '[:lower:]')

  step "Creating job → outlet $OUTLET_ID is auto-created (country: DE via WireMock)"
  JOB_ID=$(curl -sf -X POST "$API/jobs" \
    -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" \
    -d "{\"outletId\":\"$OUTLET_ID\",\"vehicleFin\":\"$VEHICLE_FIN\"}" | jq -r '.jobId')
  ok "Job created: $JOB_ID"

  step "Outlet state BEFORE event"
  curl -sf "$API/outlets/$OUTLET_ID" -H "Authorization: Bearer $TOKEN" | jq '{outletId,name,country,disabled}'

  step "Publishing outlet.disable event (routing key: outlet.disable)"
  publish_event "outlet.disable" "{\"outletId\":\"$OUTLET_ID\"}"
  ok "Event published"

  step "Waiting for listener to process..."
  wait_until_disabled "$OUTLET_ID"

  step "Outlet state AFTER event"
  curl -sf "$API/outlets/$OUTLET_ID" -H "Authorization: Bearer $TOKEN" | jq .

# ═════════════════════════════════════════════════════════════════════════════
# CASE 2 — disable all outlets for a country
# ═════════════════════════════════════════════════════════════════════════════
elif [ "$CASE" = "country" ]; then
  COUNTRY="DE"

  # Create three outlets in DE by creating three jobs with different outlet IDs
  OUTLET_IDS=()
  for i in 1 2 3; do
    OID=$(uuidgen | tr '[:upper:]' '[:lower:]')
    OUTLET_IDS+=("$OID")
    step "Creating job $i → outlet $OID (country: $COUNTRY)"
    # Each vehicle needs a unique FIN; reuse DEMO0000000000001 by rotating license plates
    curl -sf -X POST "$API/jobs" \
      -H "Authorization: Bearer $TOKEN" \
      -H "Content-Type: application/json" \
      -d "{\"outletId\":\"$OID\",\"vehicleFin\":\"$VEHICLE_FIN\"}" > /dev/null
    ok "Outlet $OID created"
  done

  step "Outlet states BEFORE event"
  for OID in "${OUTLET_IDS[@]}"; do
    curl -sf "$API/outlets/$OID" -H "Authorization: Bearer $TOKEN" | jq '{outletId,name,country,disabled}'
  done

  step "Publishing outlet.disable.country event (routing key: outlet.disable.country, country: $COUNTRY)"
  publish_event "outlet.disable.country" "{\"country\":\"$COUNTRY\"}"
  ok "Event published"

  step "Waiting for listener to process..."
  sleep 2  # bulk operation — give it a moment before polling
  for OID in "${OUTLET_IDS[@]}"; do
    wait_until_disabled "$OID"
  done

  step "Outlet states AFTER event"
  for OID in "${OUTLET_IDS[@]}"; do
    curl -sf "$API/outlets/$OID" -H "Authorization: Bearer $TOKEN" | jq '{outletId,name,country,disabled}'
  done

else
  fail "Unknown case '$CASE'. Use: single | country"
fi
