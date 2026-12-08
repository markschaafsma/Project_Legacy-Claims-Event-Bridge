package com.portfolio.claimsproducer.repository;

import com.portfolio.claimsproducer.model.ClaimTrackingState;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClaimTrackingRepository extends JpaRepository<ClaimTrackingState, String> {
}
