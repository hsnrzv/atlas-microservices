package dev.myatlas.goals.application;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import dev.myatlas.goals.domain.Goal;
import dev.myatlas.goals.domain.GoalArea;
import dev.myatlas.goals.domain.GoalAreaRepository;
import dev.myatlas.goals.domain.GoalNode;
import dev.myatlas.goals.domain.GoalNodeRepository;
import dev.myatlas.goals.domain.GoalRepository;
import dev.myatlas.goals.domain.GoalTree;
import dev.myatlas.goals.domain.LockOverride;
import dev.myatlas.goals.domain.LockOverrideRepository;
import dev.myatlas.goals.domain.NodeDependency;
import dev.myatlas.goals.domain.NodeDependencyRepository;
import dev.myatlas.goals.domain.NoteRepository;
import dev.myatlas.goals.domain.Reward;
import dev.myatlas.goals.domain.RewardRepository;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;

/** Loads goals with their trees; lists are loaded with one query per table (no N+1). */
@Component
class GoalStateLoader {

	private final GoalRepository goals;

	private final GoalAreaRepository areas;

	private final GoalNodeRepository nodes;

	private final NodeDependencyRepository dependencies;

	private final LockOverrideRepository overrides;

	private final RewardRepository rewards;

	private final NoteRepository notes;

	GoalStateLoader(GoalRepository goals, GoalAreaRepository areas, GoalNodeRepository nodes,
			NodeDependencyRepository dependencies, LockOverrideRepository overrides, RewardRepository rewards,
			NoteRepository notes) {
		this.goals = goals;
		this.areas = areas;
		this.nodes = nodes;
		this.dependencies = dependencies;
		this.overrides = overrides;
		this.rewards = rewards;
		this.notes = notes;
	}

	/** The owner's goal; {@code 404} for unknown and foreign goals alike. */
	Goal goal(OwnerId owner, UUID goalId) {
		return goals.findByIdAndOwnerId(goalId, owner.value()).orElseThrow(() -> AtlasException.notFound("Goal"));
	}

	GoalState load(OwnerId owner, UUID goalId) {
		return load(goal(owner, goalId));
	}

	GoalState load(Goal goal) {
		UUID goalId = goal.getId();
		Reward goalReward = null;
		Map<UUID, Reward> nodeRewards = new HashMap<>();
		for (Reward reward : rewards.findByGoalId(goalId)) {
			if (reward.getNodeId() == null) {
				goalReward = reward;
			}
			else {
				nodeRewards.put(reward.getNodeId(), reward);
			}
		}
		Map<UUID, Long> noteCounts = new HashMap<>();
		for (Object[] row : notes.countByNode(goalId)) {
			noteCounts.put((UUID) row[0], ((Number) row[1]).longValue());
		}
		GoalTree tree = new GoalTree(goal, nodes.findByGoalId(goalId),
				dependencies.findByGoalIdOrderByCreatedAtAscIdAsc(goalId),
				overrides.findByGoalIdAndRevokedAtIsNull(goalId));
		return new GoalState(tree, areas.findByGoalId(goalId), goalReward, nodeRewards, noteCounts);
	}

	/** States of the given goals in the given order (without note counts). */
	List<GoalState> loadAll(List<Goal> page) {
		if (page.isEmpty()) {
			return List.of();
		}
		List<UUID> ids = page.stream().map(Goal::getId).toList();
		Map<UUID, List<GoalArea>> areasByGoal = group(areas.findByGoalIdIn(ids), GoalArea::getGoalId);
		Map<UUID, List<GoalNode>> nodesByGoal = group(nodes.findByGoalIdIn(ids), GoalNode::getGoalId);
		Map<UUID, List<NodeDependency>> edgesByGoal = group(dependencies.findByGoalIdIn(ids),
				NodeDependency::getGoalId);
		Map<UUID, List<LockOverride>> overridesByGoal = group(overrides.findByGoalIdInAndRevokedAtIsNull(ids),
				LockOverride::getGoalId);
		Map<UUID, List<Reward>> rewardsByGoal = group(rewards.findByGoalIdIn(ids), Reward::getGoalId);
		List<GoalState> states = new ArrayList<>(page.size());
		for (Goal goal : page) {
			UUID id = goal.getId();
			Reward goalReward = null;
			Map<UUID, Reward> nodeRewards = new HashMap<>();
			for (Reward reward : rewardsByGoal.getOrDefault(id, List.of())) {
				if (reward.getNodeId() == null) {
					goalReward = reward;
				}
				else {
					nodeRewards.put(reward.getNodeId(), reward);
				}
			}
			GoalTree tree = new GoalTree(goal, nodesByGoal.getOrDefault(id, List.of()),
					edgesByGoal.getOrDefault(id, List.of()), overridesByGoal.getOrDefault(id, List.of()));
			states.add(new GoalState(tree, areasByGoal.getOrDefault(id, List.of()), goalReward, nodeRewards,
					Map.of()));
		}
		return states;
	}

	private static <T> Map<UUID, List<T>> group(Collection<T> items, Function<T, UUID> key) {
		return items.stream().collect(Collectors.groupingBy(key));
	}

}
