package com.portfolio.claimsproducer.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Records the last status the producer observed for each claim, so
 * previousStatus in the emitted event is correct even across a service
 * restart (the legacy row itself only ever holds the *current* status).
 */
@Entity
@Table(name = "claim_tracking", schema = "integration")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ClaimTrackingState {

    @Id
    @Column(name = "claim_number")
    private String claimNumber;

    @Column(name = "last_known_status", nullable = false)
    private String lastKnownStatus;
}
