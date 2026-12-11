package com.portfolio.claimsconsumer.repository;

import com.portfolio.claimsconsumer.model.ClaimHistoryEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClaimHistoryRepository extends JpaRepository<ClaimHistoryEntry, Long> {

    List<ClaimHistoryEntry> findByClaimNumberOrderByChangedAtAsc(String claimNumber);
}
