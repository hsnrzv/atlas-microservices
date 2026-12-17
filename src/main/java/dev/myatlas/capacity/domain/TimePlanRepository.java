package dev.myatlas.capacity.domain;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TimePlanRepository extends JpaRepository<TimePlan, UUID> {

	/** The plan's entries: goal-level first, then by period start. */
	@Query("""
			select t from TimePlan t where t.goalId = :goalId
			order by case when t.nodeId is null then 0 else 1 end, t.periodFrom, t.id""")
	List<TimePlan> findByGoalId(UUID goalId);

	List<TimePlan> findByGoalIdIn(Collection<UUID> goalIds);

	@Modifying
	@Query("delete from TimePlan t where t.goalId = :goalId")
	int deleteByGoalId(UUID goalId);

	@Modifying
	@Query("delete from TimePlan t where t.goalId = :goalId and t.nodeId in :nodeIds")
	int deleteByGoalIdAndNodeIdIn(UUID goalId, Collection<UUID> nodeIds);

}
