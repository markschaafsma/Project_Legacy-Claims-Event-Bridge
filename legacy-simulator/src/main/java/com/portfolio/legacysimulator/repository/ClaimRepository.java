package com.portfolio.legacysimulator.repository;

import com.portfolio.legacysimulator.model.Claim;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClaimRepository extends JpaRepository<Claim, Long> {

    List<Claim> findByStatusIn(List<Claim.ClaimStatus> statuses);
}
