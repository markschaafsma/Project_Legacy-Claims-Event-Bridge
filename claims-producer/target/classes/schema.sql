-- The producer's own schema. It never creates, alters, or writes to
-- anything in the legacy `public` schema — that's owned by the legacy
-- system, and this service only ever reads from it.

CREATE SCHEMA IF NOT EXISTS integration;

CREATE TABLE IF NOT EXISTS integration.poll_state (
    id             BIGINT PRIMARY KEY,
    last_polled_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE IF NOT EXISTS integration.claim_tracking (
    claim_number      VARCHAR(50) PRIMARY KEY,
    last_known_status VARCHAR(30) NOT NULL
);

INSERT INTO integration.poll_state (id, last_polled_at)
VALUES (1, '1970-01-01T00:00:00Z')
ON CONFLICT (id) DO NOTHING;
