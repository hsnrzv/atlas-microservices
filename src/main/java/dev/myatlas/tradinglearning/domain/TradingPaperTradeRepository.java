package dev.myatlas.tradinglearning.domain;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface TradingPaperTradeRepository
		extends JpaRepository<TradingPaperTrade, UUID>, JpaSpecificationExecutor<TradingPaperTrade> {

	Optional<TradingPaperTrade> findByIdAndOwnerId(UUID id, UUID ownerId);

}
