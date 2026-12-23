package dev.myatlas.tradinglearning.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface TradingTopicRepository
		extends JpaRepository<TradingTopic, UUID>, JpaSpecificationExecutor<TradingTopic> {

	Optional<TradingTopic> findByIdAndOwnerId(UUID id, UUID ownerId);

	boolean existsByIdAndOwnerId(UUID id, UUID ownerId);

	boolean existsByOwnerIdAndNameIgnoreCaseAndIdNot(UUID ownerId, String name, UUID id);

	List<TradingTopic> findByOwnerIdAndGoalId(UUID ownerId, UUID goalId);

	List<TradingTopic> findByOwnerIdAndNodeIdIn(UUID ownerId, Collection<UUID> nodeIds);

}
