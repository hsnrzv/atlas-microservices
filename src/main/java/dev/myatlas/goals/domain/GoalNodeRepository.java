package dev.myatlas.goals.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface GoalNodeRepository extends JpaRepository<GoalNode, UUID> {

	List<GoalNode> findByGoalId(UUID goalId);

	boolean existsByIdAndGoalId(UUID id, UUID goalId);

	List<GoalNode> findByGoalIdIn(Collection<UUID> goalIds);

	/** The goal a node belongs to, if it belongs to one of the owner's goals. */
	@Query("select n.goalId from GoalNode n, Goal g where n.id = :nodeId and g.id = n.goalId and g.ownerId = :ownerId")
	Optional<UUID> findGoalIdOfOwnedNode(UUID nodeId, UUID ownerId);

}
