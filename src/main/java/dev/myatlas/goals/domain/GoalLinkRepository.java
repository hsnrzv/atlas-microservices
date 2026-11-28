package dev.myatlas.goals.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface GoalLinkRepository extends JpaRepository<GoalLink, UUID> {

	/** Links from or to the goal, oldest first. */
	@Query("select l from GoalLink l where l.ownerId = :ownerId and (l.sourceGoalId = :goalId or l.targetGoalId = :goalId) order by l.createdAt, l.id")
	List<GoalLink> findInvolving(UUID ownerId, UUID goalId);

	List<GoalLink> findByOwnerIdAndLinkType(UUID ownerId, LinkType linkType);

	Optional<GoalLink> findBySourceGoalIdAndTargetGoalIdAndLinkType(UUID sourceGoalId, UUID targetGoalId,
			LinkType linkType);

}
