package com.portfolio.claimsconsumer.repository;

import com.portfolio.claimsconsumer.model.ClaimCurrentState;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClaimCurrentStateRepository extends JpaRepository<ClaimCurrentState, String> {
}
