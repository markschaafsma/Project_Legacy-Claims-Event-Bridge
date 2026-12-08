# Legacy Claims Event Bridge

A portfolio project demonstrating current backend-integration practice against
a simulated legacy system: polling-based change detection, Kafka event
streaming with schema safety, and Testcontainers-based integration testing.

## Why this project exists

Most legacy claims/policy admin systems: no APIs, no events, just a database
a batch job updates overnight. Modern consumers (analytics, dashboards, other
services) need a real-time view without touching the legacy database
directly. This project builds that bridge, end to end.

## Architecture (full project — built incrementally over 4 weeks)

```
[Legacy Simulator] --(DB polling)--> [Producer] --(Kafka/Avro)--> [Consumer] --> [Read Model API]
   Postgres                                                                       Postgres + REST
```

| Week | Component | Status |
|------|-----------|--------|
| 1 | Legacy simulator | ✅ |
| 2 | Poller + Kafka producer | ✅ |
| 3 | Consumer + read model + REST API | ⏳ |
| 4 | Testcontainers integration tests | ⏳ |

## Week 1: Legacy Simulator

`legacy-simulator/` is a standalone Spring Boot app that plays the role of
the legacy system. It deliberately has **no REST API and no event
publishing** — that's the point. It's a Postgres table that an internal
scheduled job mutates over time, exactly like a real legacy batch process.
Week 2's producer service will have to read this from the outside, the way
a real integration engineer would.

### What it does

- Seeds 20 claims in `SUBMITTED` status on first startup
- Every 30 seconds, a scheduled job randomly advances a subset of in-flight
  claims: `SUBMITTED → UNDER_REVIEW → APPROVED / DENIED`
- Logs each transition to the console so you can watch it work

### Prerequisites

- Docker + Docker Compose
- Java 17+
- Maven (or use the included `mvnw` if you add the wrapper — see note below)

### Run it

```bash
# 1. Start the environment (Postgres now; Kafka + Schema Registry are
#    included and ready for Week 2, so you don't have to touch this file again)
docker compose up -d

# 2. Confirm Postgres is healthy
docker compose ps

# 3. Run the legacy simulator
cd legacy-simulator
mvn spring-boot:run
```

### Verify it's working

In another terminal, connect to the database directly (this is intentional —
there's no API yet, so direct DB inspection is how you'll confirm behaviour,
same as a real legacy-integration discovery phase):

```bash
docker exec -it legacy-claims-db psql -U legacy_app -d legacy_claims

# Inside psql:
SELECT claim_number, status, updated_at FROM claims ORDER BY updated_at DESC;
```

Run that query every 30-60 seconds and you should see `status` and
`updated_at` values changing on a handful of rows each time — that's the
batch job simulating real legacy system behaviour.

You should also see log lines like this in the `mvn spring-boot:run` console:

```
Claim CLM-1007 advanced: SUBMITTED -> UNDER_REVIEW
Claim CLM-1003 advanced: UNDER_REVIEW -> APPROVED
```

### Shut down

#### legacy-simulator shutdown

```bash
Ctrl-C                     # In terminal when app started from that terminal (with mvn spring-boot:run)
```

#### PSQL interactive session shutdown

```bash
\q                         # to quit the psql session
````

#### Docker Containers Shutdown

```bash
docker compose down        # stop containers, keep data
docker compose down -v     # stop containers and wipe data (fresh reseed next run)
```

### Note on the Maven wrapper

This scaffold assumes a local Maven install. If you'd rather not depend on
that, generate the wrapper once you're in `legacy-simulator/`:

```bash
mvn -N wrapper:wrapper
```

That commits `mvnw`/`mvnw.cmd` so the run command becomes `./mvnw spring-boot:run`
and anyone cloning the repo doesn't need Maven installed globally.

## Week 2: Poller + Kafka Producer

`claims-producer/` is a separate Spring Boot service — no shared code with
`legacy-simulator`, deliberately, since in a real integration project you
rarely get to touch the legacy team's codebase.

### What it does

- Polls `public.claims` (the legacy table) every 15s for rows changed since
  the last confirmed high-water mark
- Publishes each change as an Avro `ClaimStatusChanged` event to the
  `claim-status-changed` Kafka topic, validated against Schema Registry
- Tracks its own state in a separate `integration` schema in the *same*
  Postgres database — `poll_state` (high-water mark) and `claim_tracking`
  (last known status per claim, so `previousStatus` survives a restart)
- Never writes to, alters, or owns anything in the legacy `public` schema —
  enforced three ways: a read-only `LegacyClaim` entity marked `@Immutable`,
  a repository interface that doesn't even expose `save()`/`delete()`, and
  `ddl-auto: none` in its own JPA config

### Delivery semantics (read this before you run it)

This is **at-least-once** delivery, on purpose. If a Kafka publish fails
mid-batch, the poller stops advancing its high-water mark right there —
it does not skip ahead. That row (and anything after it in that batch) gets
picked up and republished on the next cycle. The trade-off: a downstream
consumer (Week 3) must be idempotent, since it may see the same event twice.

**Known limitation:** if a claim changes status twice between two 15s poll
cycles, only the latest state is observed — the intermediate transition is
lost. Fixing that properly means reading the database's transaction log
(CDC, e.g. Debezium) instead of polling snapshots. Polling was the right
call for this project: no extra infrastructure, and no elevated DB access
that you often won't have on a real legacy system.

### Run it

```bash
# Kafka + Schema Registry are already defined in docker-compose.yml from
# Week 1 — if they're not already running:
docker compose up -d

cd claims-producer
mvn spring-boot:run
```

### Verify it's working

1. **Confirm the schema registered:**

   ```bash
   curl -s http://localhost:8081/subjects | jq
   # → ["claim-status-changed-value"]

   curl -s http://localhost:8081/subjects/claim-status-changed-value/versions/latest | jq
   ```

2. **Watch the producer's own state update** (separate terminal):

   ```bash
   docker exec -it legacy-claims-db psql -U legacy_app -d legacy_claims

   SELECT * FROM integration.poll_state;
   SELECT * FROM integration.claim_tracking ORDER BY claim_number;
   ```

   `last_polled_at` should advance every ~15-30s while `legacy-simulator` is
   running and moving claims through statuses.

3. **Confirm messages are landing on the topic** (byte count is enough at
   this stage — Avro-encoded values won't print cleanly without a schema-aware
   consumer, which Week 3's consumer service provides properly):

   ```bash
   docker exec -it claims-kafka kafka-run-class kafka.tools.GetOffsetShell \
     --broker-list localhost:9092 --topic claim-status-changed
   ```

   The offset should keep climbing as `legacy-simulator` produces more
   changes.

   Alternatively, open confluent in a browser and inspect there:
   ```
   http://localhost:9021/clusters
   ``` 

4. **Test the at-least-once behaviour deliberately:** stop `claims-producer`
   mid-run (Ctrl+C), let `legacy-simulator` advance a few more claims, then
   restart the producer. Check `integration.poll_state` before and after —
   you should see it pick up exactly where it left off, not from zero and
   not skipping the claims that changed while it was down.

### Shut down

Same as Week 1 — `docker compose down` (or `-v` to wipe all data, including
`integration.*` tables, and reseed fresh next run).

## Next: Week 3

Build a `claims-consumer` service that:
- Consumes `claim-status-changed` events (Avro, schema-aware deserializer)
- Builds a denormalized read model in its own database/schema
- Exposes it via `GET /claims/{id}/status` and `GET /claims/{id}/history`
- Must be idempotent — dedupe on `(claimNumber, changedAt)` — since the
  producer guarantees at-least-once, not exactly-once, delivery

No changes needed to `docker-compose.yml` for Week 3.
