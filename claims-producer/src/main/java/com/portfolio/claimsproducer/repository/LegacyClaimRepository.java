package com.portfolio.claimsproducer.repository;

import com.portfolio.claimsproducer.model.LegacyClaim;
import org.springframework.data.repository.Repository;

import java.time.Instant;
import java.util.List;

/**
 * Deliberately extends the bare Spring Data {@link Repository} marker
 * interface rather than {@link org.springframework.data.repository.CrudRepository}
 * or JpaRepository. Those expose save()/delete() — this service should
 * never be able to call them on a table it doesn't own, even by accident.
 */
public interface LegacyClaimRepository extends Repository<LegacyClaim, Long> {

    List<LegacyClaim> findByUpdatedAtAfterOrderByUpdatedAtAsc(Instant updatedAt);
}
