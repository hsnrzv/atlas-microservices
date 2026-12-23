package dev.myatlas.career.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface LearningItemRepository
		extends JpaRepository<LearningItem, UUID>, JpaSpecificationExecutor<LearningItem> {

	Optional<LearningItem> findByIdAndOwnerId(UUID id, UUID ownerId);

	List<LearningItem> findByOwnerIdAndGoalId(UUID ownerId, UUID goalId);

	List<LearningItem> findByOwnerIdAndNodeIdIn(UUID ownerId, Collection<UUID> nodeIds);

}
