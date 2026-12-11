-- This service's own schema. Never touches the legacy `public` schema or
-- the producer's `integration` schema — same ownership discipline as
-- claims-producer.

CREATE SCHEMA IF NOT EXISTS readmodel;

CREATE TABLE IF NOT EXISTS readmodel.claim_current_state (
    claim_number   VARCHAR(50) PRIMARY KEY,
    claimant_name  VARCHAR(255) NOT NULL,
    status         VARCHAR(30) NOT NULL,
    amount         NUMERIC(12, 2) NOT NULL,
    last_event_at  TIMESTAMPTZ NOT NULL
);

CREATE TABLE IF NOT EXISTS readmodel.claim_history (
    id               BIGSERIAL PRIMARY KEY,
    claim_number     VARCHAR(50) NOT NULL,
    previous_status  VARCHAR(30),
    new_status       VARCHAR(30) NOT NULL,
    amount           NUMERIC(12, 2) NOT NULL,
    changed_at       TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_claim_history_claim_number
    ON readmodel.claim_history (claim_number, changed_at);
