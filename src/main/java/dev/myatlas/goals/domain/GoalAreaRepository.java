package dev.myatlas.goals.domain;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GoalAreaRepository extends JpaRepository<GoalArea, GoalArea.Key> {

	List<GoalArea> findByGoalId(UUID goalId);

	List<GoalArea> findByGoalIdIn(Collection<UUID> goalIds);

}
