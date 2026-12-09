package com.portfolio.claimsconsumer.web;

import com.portfolio.claimsconsumer.model.ClaimCurrentState;
import com.portfolio.claimsconsumer.model.ClaimHistoryEntry;
import com.portfolio.claimsconsumer.repository.ClaimCurrentStateRepository;
import com.portfolio.claimsconsumer.repository.ClaimHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/claims")
@RequiredArgsConstructor
public class ClaimController {

    private final ClaimCurrentStateRepository currentStateRepository;
    private final ClaimHistoryRepository historyRepository;

    @GetMapping("/{claimNumber}/status")
    public ClaimCurrentState getStatus(@PathVariable String claimNumber) {
        return currentStateRepository.findById(claimNumber)
                .orElseThrow(() -> new ClaimNotFoundException(claimNumber));
    }

    @GetMapping("/{claimNumber}/history")
    public List<ClaimHistoryEntry> getHistory(@PathVariable String claimNumber) {
        if (!currentStateRepository.existsById(claimNumber)) {
            throw new ClaimNotFoundException(claimNumber);
        }
        return historyRepository.findByClaimNumberOrderByChangedAtAsc(claimNumber);
    }
}
