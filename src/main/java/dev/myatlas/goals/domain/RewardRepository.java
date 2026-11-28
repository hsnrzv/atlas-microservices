package dev.myatlas.goals.domain;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RewardRepository extends JpaRepository<Reward, UUID> {

	List<Reward> findByGoalId(UUID goalId);

	List<Reward> findByGoalIdIn(Collection<UUID> goalIds);

}
