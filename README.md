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
   Postgres                                                                         Postgres + REST
```

| Week | Component | Status |
|------|-----------|--------|
| 1 | Legacy simulator (this README) | ✅ |
| 2 | Poller + Kafka producer | ⏳ |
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

## Next: Week 2

Build a separate `producer` Spring Boot service that:
- Polls `claims` for rows where `updated_at` is newer than the last poll
  (track the high-water mark somewhere — a small `poll_state` table is the
  simplest legacy-safe option, since you can't modify the legacy schema in a
  real scenario)
- Publishes each change as an Avro event to a `claim-status-changed` Kafka
  topic, using the Schema Registry already running in `docker-compose.yml`

Kafka and Schema Registry are already defined and running from Week 1's
`docker compose up` — no changes needed to the compose file for Week 2.
