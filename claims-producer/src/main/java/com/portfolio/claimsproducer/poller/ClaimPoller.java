package com.portfolio.claimsproducer.poller;

import com.portfolio.claims.events.ClaimStatusChanged;
import com.portfolio.claimsproducer.model.ClaimTrackingState;
import com.portfolio.claimsproducer.model.LegacyClaim;
import com.portfolio.claimsproducer.model.PollState;
import com.portfolio.claimsproducer.repository.ClaimTrackingRepository;
import com.portfolio.claimsproducer.repository.LegacyClaimRepository;
import com.portfolio.claimsproducer.repository.PollStateRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Polls the legacy claims table for rows changed since the last confirmed
 * high-water mark, publishes each as an Avro event, and only advances state
 * after Kafka confirms the send.
 *
 * Delivery semantics: at-least-once. If a publish fails partway through a
 * batch, we stop advancing the high-water mark at that point rather than
 * skipping ahead — the failed (and any later) row(s) will be re-read and
 * re-published on the next poll cycle. This means a downstream consumer
 * MUST be idempotent (dedupe on claimNumber + changedAt, or use claimNumber
 * as the Kafka key with a compacted topic) — that's a deliberate, documented
 * trade-off, not an oversight.
 *
 * Known limitation: if a claim changes status twice between two poll
 * cycles, only the latest state is observed — the intermediate transition
 * is lost. Solving that properly means reading the transaction log (CDC,
 * e.g. Debezium) instead of polling snapshots. Polling was chosen here
 * because it requires no extra infrastructure and no elevated access to
 * the legacy database, which mirrors real-world constraints when you don't
 * own the legacy system.
 */
@Component
@RequiredArgsConstructor
public class ClaimPoller {

    private static final Logger log = LoggerFactory.getLogger(ClaimPoller.class);
    private static final long POLL_STATE_ID = 1L;

    private final LegacyClaimRepository legacyClaimRepository;
    private final PollStateRepository pollStateRepository;
    private final ClaimTrackingRepository trackingRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${app.claims.topic}")
    private String topic;

    @Scheduled(fixedDelay = 15_000)
    @Transactional
    public void pollAndPublish() {
        PollState state = pollStateRepository.findById(POLL_STATE_ID)
                .orElseGet(() -> {
                    PollState fresh = new PollState();
                    fresh.setId(POLL_STATE_ID);
                    fresh.setLastPolledAt(Instant.EPOCH);
                    return pollStateRepository.save(fresh);
                });

        List<LegacyClaim> changed =
                legacyClaimRepository.findByUpdatedAtAfterOrderByUpdatedAtAsc(state.getLastPolledAt());

        if (changed.isEmpty()) {
            log.debug("No claim changes since {}", state.getLastPolledAt());
            return;
        }

        log.info("Found {} changed claim(s) since {}", changed.size(), state.getLastPolledAt());
        Instant newHighWaterMark = state.getLastPolledAt();

        for (LegacyClaim claim : changed) {
            String previousStatus = trackingRepository.findById(claim.getClaimNumber())
                    .map(ClaimTrackingState::getLastKnownStatus)
                    .orElse(null);

            ClaimStatusChanged event = ClaimStatusChanged.newBuilder()
                    .setClaimNumber(claim.getClaimNumber())
                    .setClaimantName(claim.getClaimantName())
                    .setPreviousStatus(previousStatus)
                    .setNewStatus(claim.getStatus())
                    .setAmount(claim.getAmount().toPlainString())
                    .setChangedAt(claim.getUpdatedAt().toEpochMilli())
                    .build();

            try {
                // Blocking send: we need publish confirmation before we
                // advance state, so we deliberately don't fire-and-forget.
                kafkaTemplate.send(topic, claim.getClaimNumber(), event).get(10, TimeUnit.SECONDS);
            } catch (Exception e) {
                log.error("Publish failed for claim {} — stopping this cycle here; " +
                        "it will be retried on the next poll.", claim.getClaimNumber(), e);
                break; // do not advance past a failed publish
            }

            ClaimTrackingState tracking = trackingRepository.findById(claim.getClaimNumber())
                    .orElse(new ClaimTrackingState(claim.getClaimNumber(), claim.getStatus()));
            tracking.setLastKnownStatus(claim.getStatus());
            trackingRepository.save(tracking);

            log.info("Published claim {}: {} -> {}", claim.getClaimNumber(), previousStatus, claim.getStatus());

            if (claim.getUpdatedAt().isAfter(newHighWaterMark)) {
                newHighWaterMark = claim.getUpdatedAt();
            }
        }

        if (newHighWaterMark.isAfter(state.getLastPolledAt())) {
            state.setLastPolledAt(newHighWaterMark);
            pollStateRepository.save(state);
        }
    }
}
