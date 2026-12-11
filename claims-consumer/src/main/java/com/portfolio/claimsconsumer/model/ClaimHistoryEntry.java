package com.portfolio.claimsconsumer.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Append-only — one row per event the consumer actually applied (duplicates
 * from at-least-once redelivery are filtered out before a row is written
 * here, same guard as ClaimCurrentState). Backs GET /claims/{id}/history.
 */
@Entity
@Table(name = "claim_history", schema = "readmodel")
@Getter
@Setter
@NoArgsConstructor
public class ClaimHistoryEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "claim_number", nullable = false)
    private String claimNumber;

    @Column(name = "previous_status")
    private String previousStatus;

    @Column(name = "new_status", nullable = false)
    private String newStatus;

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;
}
