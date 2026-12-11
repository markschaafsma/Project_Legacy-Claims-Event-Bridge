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
| 3 | Consumer + read model + REST API | ✅ |
| 4 | Testcontainers integration tests | ⏳ |

## Week 1: Legacy Simulator

`legacy-simulator/` is a standalone Spring Boot app that plays the role of
the legacy system. It deliberately has **no REST API and no event
publishing** — that's the point. It's a Postgres table that an internal
scheduled job mutates over time, exactly like a real legacy batch process.
Week 2's producer service will have to read this from the outside, the way
a real integration engineer would.

### What it does

- Seeds 30 claims in `SUBMITTED` status on first startup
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

3. **Confirm messages are landing on the topic.** Easiest option: open
   [Confluent Control Center](http://localhost:9021) and browse the
   `claim-status-changed` topic directly — it decodes Avro automatically
   using Schema Registry, so you can read actual event contents without
   writing a consumer first. Command-line alternative (offset count only,
   since raw Avro bytes won't print cleanly without a schema-aware
   consumer):

   ```bash
   docker exec -it claims-kafka kafka-run-class kafka.tools.GetOffsetShell \
     --broker-list localhost:9092 --topic claim-status-changed
   ```
   Either way, you should see activity climbing as `legacy-simulator`
   produces more changes.

4. **Test the at-least-once behaviour deliberately:** stop `claims-producer`
   mid-run (Ctrl+C), let `legacy-simulator` advance a few more claims, then
   restart the producer. Check `integration.poll_state` before and after —
   you should see it pick up exactly where it left off, not from zero and
   not skipping the claims that changed while it was down.

### Shut down

Same as Week 1 — `docker compose down` (or `-v` to wipe all data, including
`integration.*` tables, and reseed fresh next run).

## Week 3: Consumer + Read Model + REST API

`claims-consumer/` is the third standalone service — same pattern as the
other two, no shared code. It consumes events, builds a read model, and
exposes it over REST. This is the component that makes the project
demo-able end to end: you can now actually ask "what's the status of claim
X" and get an answer.

### What it does

- `@KafkaListener` consumes `claim-status-changed` events with a dedicated
  consumer group (`claims-consumer-group`)
- Applies each event to two tables in its own `readmodel` schema:
  - `claim_current_state` — one row per claim, upserted on every event.
    Backs `GET /claims/{claimNumber}/status`.
  - `claim_history` — append-only, one row per event actually applied.
    Backs `GET /claims/{claimNumber}/history`.
- Manually acknowledges each message only after both writes commit — if the
  transaction fails, the offset is never advanced, and Kafka redelivers

### Idempotency (the part that actually matters here)

The producer guarantees **at-least-once** delivery (see Week 2). This
consumer will see duplicate events — that's expected, not a bug to chase.
The guard: an event is only applied if its `changedAt` is strictly after
the claim's current `last_event_at` in `claim_current_state`. A duplicate
event's `changedAt` equals what's already stored, so it's silently
skipped — no error, no dead-letter, just a no-op.

**Ordering** is safe to rely on because the producer keys every Kafka
message by `claimNumber`, and Kafka guarantees ordering within a partition.
All events for one claim land in the same partition and arrive in order.
That guarantee would break if the topic were ever repartitioned, or if the
producer stopped keying by `claimNumber` — worth being able to say this
explicitly in an interview rather than treating ordering as a generic,
unconditional Kafka guarantee.

### Run it

```bash
# Postgres, Kafka, Schema Registry, Control Center already running from
# Weeks 1-2 — if not:
docker compose up -d

cd claims-consumer
mvn spring-boot:run
```

### Verify it's working

1. **Check the REST API directly** — pick any claim number from
   `legacy-simulator`'s seed data (e.g. `CLM-1001`) once it's had time to
   move through a few statuses:
   ```bash
   curl -s http://localhost:8080/claims/CLM-1001/status | jq
   curl -s http://localhost:8080/claims/CLM-1001/history | jq
   ```

2. **Confirm idempotency directly, not just by assertion.** Stop
   `claims-consumer` (Ctrl+C) before it's processed everything, then
   restart it. Because `enable.auto.commit=false` and acks only happen
   after a successful write, any event that was consumed but not yet
   acked will be redelivered. Check `claim_history` row counts before and
   after restart — they should **not** double, even though some events
   were reprocessed. This is the single best idempotency demo you can show
   in an interview: it's not a claim, it's a thing you can reproduce live.

3. **Confirm rebuild-from-scratch works** (good live-demo trick): stop the
   consumer, wipe its read model, and reset its consumer group to replay
   the full topic from the start:
   ```bash
   docker exec -it legacy-claims-db psql -U legacy_app -d legacy_claims \
     -c "TRUNCATE readmodel.claim_current_state, readmodel.claim_history;"

   docker exec -it claims-kafka kafka-consumer-groups \
     --bootstrap-server localhost:9092 \
     --group claims-consumer-group \
     --topic claim-status-changed \
     --reset-offsets --to-earliest --execute

   cd claims-consumer && mvn spring-boot:run
   ```
   The read model should rebuild itself to match current state from the
   full event history — demonstrating that the read model is a *projection*
   of the event log, not the source of truth itself.

### Shut down

Same as Weeks 1-2.

## Appendix: the shared-schema-module alternative (not built here)

`claims-producer` and `claims-consumer` each keep their own copy of
`claim-status-changed.avsc`. That's a deliberate choice for a 3-service
portfolio project (see Week 3 scoping discussion), but it's worth knowing
what the "correct for a real multi-team system" version looks like, since
this is a fair interview question.

**What changes:**

```
legacy-claims-event-bridge/
  claims-events-schema/      <- NEW: a 4th Maven module
    pom.xml
    src/main/avro/claim-status-changed.avsc
  claims-producer/
    pom.xml                  <- depends on claims-events-schema, no .avsc of its own
  claims-consumer/
    pom.xml                  <- depends on claims-events-schema, no .avsc of its own
  pom.xml                    <- NEW: parent POM with <modules> listing all four
```

`claims-events-schema`'s only job is to hold the `.avsc` file and run the
`avro-maven-plugin` to generate and package the `ClaimStatusChanged` Java
class into a JAR. `claims-producer` and `claims-consumer` then depend on
that JAR as an ordinary Maven dependency instead of generating their own
copy of the class:

```xml
<dependency>
    <groupId>com.portfolio</groupId>
    <artifactId>claims-events-schema</artifactId>
    <version>${project.version}</version>
</dependency>
```

A root `pom.xml` with `<packaging>pom</packaging>` and a `<modules>` list
ties all four together so `mvn install` from the root builds them in the
correct dependency order.

**What this actually buys you:**
- One canonical copy of the schema — can't have producer and consumer
  silently drift onto different versions of the same `.avsc`
- Schema changes become a single, reviewable diff in one place

**What it costs — and why it's a genuine trade-off, not a strict
upgrade:**
- `claims-events-schema` has to be `mvn install`-ed (or published to a
  repository) *before* the other two modules can build — a real step your
  CI pipeline needs to know about, not just a folder you can edit freely
- Changing the schema now requires bumping a module version and
  re-releasing it before producer or consumer can even compile against the
  new shape — compared to Option A, where you edit a file in place and
  rebuild that one service
- In a real organisation this coordination is usually solved one level up
  — a schema registry with enforced compatibility rules (which this project
  already has, via Confluent Schema Registry) partly substitutes for a
  shared Maven module, since compatibility is checked at publish time
  regardless of whether the Java class itself is shared or duplicated

**The honest interview answer:** "I duplicated the schema file across two
services because this is a 3-service solo project and the coordination
overhead of a shared module isn't worth it at this scale. In a real
multi-team system I'd extract a shared schema module or an IDL-first
pipeline, and lean on Schema Registry's compatibility enforcement to catch
drift at publish time regardless." That sentence demonstrates you understand
the trade-off rather than not knowing the pattern exists.

## Next: Week 4

Testcontainers-based integration tests: spin up real Postgres, Kafka, and
Schema Registry in the test lifecycle (not mocks) and verify the full
pipeline — a claim status change in the simulator's DB eventually appears
correctly in the consumer's REST API. This is the single highest-signal
addition to the portfolio: most legacy-era engineers still mock the Kafka
client in tests, and being able to say "no, I spun up a real broker" is a
concrete differentiator.
