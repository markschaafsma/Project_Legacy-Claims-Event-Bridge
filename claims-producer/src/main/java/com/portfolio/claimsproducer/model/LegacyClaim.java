package com.portfolio.claimsproducer.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Read-only view onto the legacy system's claims table.
 *
 * Status is deliberately typed as String, not an enum shared with
 * legacy-simulator — this service doesn't own that schema and shouldn't
 * assume it can enumerate every value the legacy system might ever produce.
 *
 * @Immutable + no setters + a Repository (not JpaRepository) interface below
 * are three separate guardrails against this service ever writing back to
 * a table it doesn't own.
 */
@Entity
@Immutable
@Table(name = "claims", schema = "public")
@Getter
@NoArgsConstructor
public class LegacyClaim {

    @Id
    private Long id;

    @Column(name = "claim_number")
    private String claimNumber;

    @Column(name = "claimant_name")
    private String claimantName;

    @Column(name = "status")
    private String status;

    @Column(name = "amount")
    private BigDecimal amount;

    @Column(name = "updated_at")
    private Instant updatedAt;
}
