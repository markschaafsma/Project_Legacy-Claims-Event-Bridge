package com.portfolio.legacysimulator.scheduler;

import com.portfolio.legacysimulator.model.Claim;
import com.portfolio.legacysimulator.model.Claim.ClaimStatus;
import com.portfolio.legacysimulator.repository.ClaimRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Random;

/**
 * Simulates the kind of overnight/periodic batch job that real legacy claims
 * systems run: pick claims that aren't in a terminal state and move them
 * forward. No hooks, no notifications, no events — just row updates. This is
 * exactly the "how do we even know something changed?" problem Week 2's
 * poller has to solve.
 */
@Component
@RequiredArgsConstructor
public class ClaimStatusScheduler {

    private static final Logger log = LoggerFactory.getLogger(ClaimStatusScheduler.class);
    private static final List<ClaimStatus> IN_FLIGHT = List.of(ClaimStatus.SUBMITTED, ClaimStatus.UNDER_REVIEW);

    private final ClaimRepository claimRepository;
    private final Random random = new Random();

    // Runs every 30s so you can watch state changes happen live during dev.
    // Slow this down (e.g. fixedDelay = 300000) once the poller is built,
    // to better mimic a real overnight batch cadence.
    @Scheduled(fixedDelay = 30_000)
    @Transactional
    public void advanceClaims() {
        List<Claim> inFlight = claimRepository.findByStatusIn(IN_FLIGHT);
        if (inFlight.isEmpty()) {
            log.info("No in-flight claims to advance.");
            return;
        }

        // Advance a random subset each run, not all of them — real batch
        // jobs don't move every record every cycle.
        int numToAdvance = 1 + random.nextInt(Math.max(1, inFlight.size() / 3 + 1));
        for (int i = 0; i < numToAdvance && i < inFlight.size(); i++) {
            Claim claim = inFlight.get(random.nextInt(inFlight.size()));
            ClaimStatus currentStatus = claim.getStatus();
            ClaimStatus nextStatus = nextStatus(currentStatus);
            claim.setStatus(nextStatus);
            claim.setUpdatedAt(Instant.now());
            claimRepository.save(claim);
            log.info("Claim {} advanced: {} -> {}", claim.getClaimNumber(), currentStatus, nextStatus);
        }
    }

    private ClaimStatus nextStatus(ClaimStatus current) {
        return switch (current) {
            case SUBMITTED -> ClaimStatus.UNDER_REVIEW;
            case UNDER_REVIEW -> random.nextBoolean() ? ClaimStatus.APPROVED : ClaimStatus.DENIED;
            default -> current; // already terminal, shouldn't be reached
        };
    }
}
