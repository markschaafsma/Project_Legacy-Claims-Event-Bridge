package com.portfolio.claimsconsumer.consumer;

import com.portfolio.claims.events.ClaimStatusChanged;
import com.portfolio.claimsconsumer.model.ClaimCurrentState;
import com.portfolio.claimsconsumer.model.ClaimHistoryEntry;
import com.portfolio.claimsconsumer.repository.ClaimCurrentStateRepository;
import com.portfolio.claimsconsumer.repository.ClaimHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

/**
 * Applies claim-status-changed events to the read model.
 *
 * Idempotency: the producer guarantees at-least-once delivery, so this
 * consumer WILL see duplicate events on redelivery (e.g. after a consumer
 * restart before an offset commit lands). The guard is simple: an event is
 * only applied if its changedAt is strictly after the claim's current
 * lastEventAt. A duplicate event's changedAt will equal what's already
 * stored, so it's a no-op — not an error, not a retry, just silently
 * correct.
 *
 * Ordering: safe to rely on here because the producer keys every event by
 * claimNumber, and Kafka guarantees ordering within a partition. All events
 * for a given claim land in the same partition and arrive in order. This
 * guarantee would NOT hold if the topic were repartitioned or if the
 * producer ever stopped keying by claimNumber — worth stating explicitly
 * rather than leaving as an implicit assumption.
 */
@Component
@RequiredArgsConstructor
public class ClaimEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(ClaimEventConsumer.class);

    private final ClaimCurrentStateRepository currentStateRepository;
    private final ClaimHistoryRepository historyRepository;

    @KafkaListener(topics = "${app.claims.topic}", groupId = "${spring.kafka.consumer.group-id}")
    @Transactional
    public void onClaimStatusChanged(ClaimStatusChanged event, Acknowledgment ack) {
        String claimNumber = event.getClaimNumber().toString();
        Instant changedAt = Instant.ofEpochMilli(event.getChangedAt());

        Optional<ClaimCurrentState> existing = currentStateRepository.findById(claimNumber);

        boolean isDuplicateOrStale = existing.isPresent()
                && !changedAt.isAfter(existing.get().getLastEventAt());

        if (isDuplicateOrStale) {
            log.info("Skipping duplicate/stale event for claim {} at {} (current lastEventAt={})",
                    claimNumber, changedAt, existing.get().getLastEventAt());
            ack.acknowledge();
            return;
        }

        ClaimCurrentState state = existing.orElseGet(ClaimCurrentState::new);
        state.setClaimNumber(claimNumber);
        state.setClaimantName(event.getClaimantName().toString());
        state.setStatus(event.getNewStatus().toString());
        state.setAmount(new BigDecimal(event.getAmount().toString()));
        state.setLastEventAt(changedAt);
        currentStateRepository.save(state);

        ClaimHistoryEntry history = new ClaimHistoryEntry();
        history.setClaimNumber(claimNumber);
        history.setPreviousStatus(event.getPreviousStatus() == null ? null : event.getPreviousStatus().toString());
        history.setNewStatus(event.getNewStatus().toString());
        history.setAmount(new BigDecimal(event.getAmount().toString()));
        history.setChangedAt(changedAt);
        historyRepository.save(history);

        log.info("Applied claim {} event: {} -> {} at {}",
                claimNumber, history.getPreviousStatus(), history.getNewStatus(), changedAt);

        // Only acknowledge — advancing the consumer offset — after both
        // writes have committed. If the transaction had failed above, this
        // line is never reached, so Kafka redelivers the event next poll.
        ack.acknowledge();
    }
}
