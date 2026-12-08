package com.portfolio.claimsproducer.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Single-row table tracking the high-water mark of the last successfully
 * processed legacy claim update. Lives in the producer's own "integration"
 * schema — the legacy schema is never modified.
 */
@Entity
@Table(name = "poll_state", schema = "integration")
@Getter
@Setter
@NoArgsConstructor
public class PollState {

    @Id
    private Long id;

    @Column(name = "last_polled_at", nullable = false)
    private Instant lastPolledAt;
}
