package dev.myatlas.capacity.domain;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface GoalPlanRepository extends JpaRepository<GoalPlan, UUID> {

	Optional<GoalPlan> findByGoalIdAndOwnerId(UUID goalId, UUID ownerId);

	/** Deletes the plan; its entries go with it ({@code ON DELETE CASCADE}). */
	@Modifying
	@Query("delete from GoalPlan p where p.goalId = :goalId and p.ownerId = :ownerId")
	int deleteByGoalIdAndOwnerId(UUID goalId, UUID ownerId);

}
