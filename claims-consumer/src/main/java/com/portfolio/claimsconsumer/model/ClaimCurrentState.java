package com.portfolio.claimsconsumer.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One row per claim — "what's true right now". Backs GET /claims/{id}/status.
 *
 * lastEventAt is the idempotency/ordering guard: an incoming event is only
 * applied if its changedAt is strictly after this value. That makes the
 * consumer safe against both Kafka's at-least-once redelivery (duplicate
 * events are simply no-ops) and against receiving a stale event after a
 * newer one (shouldn't happen given per-claim partition ordering, but the
 * guard is cheap insurance and documents the assumption in code).
 */
@Entity
@Table(name = "claim_current_state", schema = "readmodel")
@Getter
@Setter
@NoArgsConstructor
public class ClaimCurrentState {

    @Id
    @Column(name = "claim_number")
    private String claimNumber;

    @Column(name = "claimant_name", nullable = false)
    private String claimantName;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    @Column(name = "last_event_at", nullable = false)
    private Instant lastEventAt;
}
