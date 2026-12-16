package dev.myatlas.goals.application;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import dev.myatlas.goals.GoalNodeRef;
import dev.myatlas.goals.GoalReward;
import dev.myatlas.goals.domain.Goal;
import dev.myatlas.goals.domain.GoalArea;
import dev.myatlas.goals.domain.GoalNode;
import dev.myatlas.goals.domain.GoalTree;
import dev.myatlas.goals.domain.LockOverride;
import dev.myatlas.goals.domain.Reward;
import dev.myatlas.ikigai.IkigaiAreaKey;

/** A goal loaded with everything its responses need; mapped to the API views here. */
final class GoalState {

	private final GoalTree tree;

	private final List<GoalArea> areas;

	private final Reward goalReward;

	private final Map<UUID, Reward> nodeRewards;

	private final Map<UUID, Long> noteCounts;

	GoalState(GoalTree tree, List<GoalArea> areas, Reward goalReward, Map<UUID, Reward> nodeRewards,
			Map<UUID, Long> noteCounts) {
		this.tree = tree;
		this.areas = areas;
		this.goalReward = goalReward;
		this.nodeRewards = nodeRewards;
		this.noteCounts = noteCounts;
	}

	Goal goal() {
		return tree.goal();
	}

	GoalTree tree() {
		return tree;
	}

	List<GoalArea> areas() {
		return areas;
	}

	Optional<Reward> goalReward() {
		return Optional.ofNullable(goalReward);
	}

	Optional<Reward> nodeReward(UUID nodeId) {
		return Optional.ofNullable(nodeRewards.get(nodeId));
	}

	/** Every goal has a primary Life Dimension (required on create, never cleared, backfilled by V12). */
	IkigaiAreaKey primaryAreaKey() {
		return areas.stream()
			.filter(GoalArea::isPrimary)
			.map(GoalArea::getAreaKey)
			.findFirst()
			.orElseThrow(
					() -> new IllegalStateException("Goal " + goal().getId() + " has no primary Life Dimension"));
	}

	List<SecondaryArea> secondaryAreas() {
		return areas.stream()
			.filter(area -> !area.isPrimary())
			.sorted(Comparator.comparing(GoalArea::getAreaKey))
			.map(area -> new SecondaryArea(area.getAreaKey(), area.getWeight()))
			.toList();
	}

	GoalNodeRef nextAvailableNode() {
		return tree.nextAvailable().map(node -> new GoalNodeRef(node.getId(), node.getTitle())).orElse(null);
	}

	GoalView toView() {
		Goal goal = goal();
		return new GoalView(goal.getId(), goal.getTitle(), goal.getOutcome(), goal.getDescription(),
				primaryAreaKey(), secondaryAreas(), goal.getPriority(), goal.getStatus(), goal.getStartDate(),
				goal.getTargetDate(), goal.getExpectedWeeklyEffortMinutes(), goal.getProgressPolicy(),
				goal.getManualProgressPercent(), tree.goalProgress(), tree.achievedWaypoints(), nextAvailableNode(),
				goalReward().map(Reward::summary).orElse(null), goal.getCompletedAt(), goal.getArchivedAt(),
				goal.getCreatedAt(), goal.getUpdatedAt(), goal.getVersion());
	}

	GoalSummaryView toSummary() {
		Goal goal = goal();
		return new GoalSummaryView(goal.getId(), goal.getTitle(), primaryAreaKey(), goal.getStatus(),
				goal.getTargetDate(), tree.goalProgress(), tree.achievedWaypoints(), nextAvailableNode(),
				goalReward().map(Reward::summary).orElse(null), goal.getVersion());
	}

	NodeView nodeView(GoalNode node) {
		GoalTree.Availability availability = tree.availability(node);
		List<NodeAvailabilityView.LockReason> reasons = availability.blockers()
			.stream()
			.map(blocker -> new NodeAvailabilityView.LockReason(blocker.getId(), blocker.getTitle(),
					blocker.getStatus()))
			.toList();
		LockOverride override = availability.override();
		NodeAvailabilityView.LockOverrideInfo overrideInfo = override == null ? null
				: new NodeAvailabilityView.LockOverrideInfo(override.getReason(), override.getCreatedAt());
		GoalReward reward = nodeReward(node.getId()).map(Reward::summary).orElse(null);
		return new NodeView(node.getId(), node.getGoalId(), node.getParentId(), node.getNodeType(), node.getTitle(),
				node.getOutcome(), node.getDescription(), node.getStatus(), node.getStartDate(), node.getDueDate(),
				node.getEffortEstimateMinutes(), node.getProgressWeight(), node.getProgressPolicy(),
				node.getManualProgressPercent(), node.getUnlockCondition(), node.getSortOrder(),
				new NodeAvailabilityView(availability.state(), reasons, overrideInfo), tree.nodeProgress(node),
				reward, tree.children(node.getId()).size(), noteCounts.getOrDefault(node.getId(), 0L),
				node.getCompletedAt(), node.getCreatedAt(), node.getUpdatedAt(), node.getVersion());
	}

	GoalTreeView treeView() {
		return new GoalTreeView(goal().getId(), goal().getVersion(),
				tree.nodesInTreeOrder().stream().map(this::nodeView).toList());
	}

}
