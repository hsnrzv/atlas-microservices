package dev.myatlas.relationship.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface LivingPlanRepository extends JpaRepository<LivingPlan, UUID>, JpaSpecificationExecutor<LivingPlan> {

	Optional<LivingPlan> findByIdAndOwnerId(UUID id, UUID ownerId);

	List<LivingPlan> findByOwnerIdAndGoalId(UUID ownerId, UUID goalId);

	List<LivingPlan> findByOwnerIdAndNodeIdIn(UUID ownerId, Collection<UUID> nodeIds);

}
