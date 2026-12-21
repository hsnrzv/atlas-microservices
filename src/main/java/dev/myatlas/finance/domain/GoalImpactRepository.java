package dev.myatlas.finance.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface GoalImpactRepository extends JpaRepository<GoalImpact, UUID>, JpaSpecificationExecutor<GoalImpact> {

	Optional<GoalImpact> findByIdAndOwnerId(UUID id, UUID ownerId);

	List<GoalImpact> findByOwnerIdAndGoalId(UUID ownerId, UUID goalId);

	long countByOwnerIdAndIdIn(UUID ownerId, Collection<UUID> ids);

	List<GoalImpact> findByOwnerIdAndNodeIdIn(UUID ownerId, Collection<UUID> nodeIds);

	List<GoalImpact> findByOwnerIdOrderByEffectiveFromAscCreatedAtAsc(UUID ownerId);

}
