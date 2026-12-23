package dev.myatlas.tradinglearning.domain;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TradingRiskReviewRepository extends JpaRepository<TradingRiskReview, UUID> {

	Page<TradingRiskReview> findByOwnerId(UUID ownerId, Pageable pageable);

	Optional<TradingRiskReview> findByIdAndOwnerId(UUID id, UUID ownerId);

}
