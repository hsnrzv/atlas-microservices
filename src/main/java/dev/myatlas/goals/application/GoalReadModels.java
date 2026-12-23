package dev.myatlas.goals.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.goals.GoalQueries;
import dev.myatlas.goals.GoalStatus;
import dev.myatlas.goals.NodeStatus;
import dev.myatlas.goals.NodeType;
import dev.myatlas.goals.RewardStatus;
import dev.myatlas.goals.domain.Goal;
import dev.myatlas.goals.domain.GoalNode;
import dev.myatlas.goals.domain.GoalNodeRepository;
import dev.myatlas.goals.domain.GoalRepository;
import dev.myatlas.goals.domain.GoalTree;
import dev.myatlas.goals.domain.NoteRepository;
import dev.myatlas.goals.domain.Reward;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.time.PlannedDate;

/**
 * Read models over the owner's goals: the published {@link GoalQueries} (BE-3.70), the Journey Overview (§9.7) and
 * Milestone Awards (§9.7a). Computed per request (B-13).
 */
@Service
@Transactional(readOnly = true)
public class GoalReadModels implements GoalQueries {

	/** Goals the read models show unless one is selected explicitly. */
	private static final Set<GoalStatus> VISIBLE = EnumSet.complementOf(EnumSet.of(GoalStatus.ARCHIVED));

	/** Target date (undated last), then creation. */
	private static final Comparator<Goal> PLAN_ORDER = Comparator
		.comparing((Goal goal) -> goal.getTargetDate() == null ? LocalDate.MAX : goal.getTargetDate().earliestDay())
		.thenComparing(Goal::getCreatedAt)
		.thenComparing(Goal::getId);

	private final GoalRepository goals;

	private final GoalNodeRepository nodes;

	private final GoalStateLoader loader;

	private final NoteRepository notes;

	GoalReadModels(GoalRepository goals, GoalNodeRepository nodes, GoalStateLoader loader, NoteRepository notes) {
		this.goals = goals;
		this.nodes = nodes;
		this.loader = loader;
		this.notes = notes;
	}

	@Override
	public List<GoalSnapshot> snapshots(OwnerId owner, Set<GoalStatus> statuses) {
		return states(owner, statuses).stream().map(GoalReadModels::snapshot).toList();
	}

	@Override
	public Optional<GoalRef> goal(OwnerId owner, UUID goalId) {
		return goals.findByIdAndOwnerId(goalId, owner.value())
			.map(goal -> new GoalRef(goal.getId(), goal.getTitle(), goal.getStatus(),
					goal.getExpectedWeeklyEffortMinutes()));
	}

	@Override
	public boolean hasNode(OwnerId owner, UUID goalId, UUID nodeId) {
		return goals.findByIdAndOwnerId(goalId, owner.value()).isPresent() && nodes.existsByIdAndGoalId(nodeId, goalId);
	}

	@Override
	public List<NoteSnapshot> notes(OwnerId owner, Collection<UUID> goalIds) {
		if (goalIds.isEmpty()) {
			return List.of();
		}
		List<UUID> owned = goals.findByOwnerIdAndIdIn(owner.value(), goalIds).stream().map(Goal::getId).toList();
		if (owned.isEmpty()) {
			return List.of();
		}
		return notes.findByGoalIdInOrderByCreatedAtAscIdAsc(owned)
			.stream()
			.map(note -> new NoteSnapshot(note.getId(), note.getGoalId(), note.getNodeId(), note.getBody(),
					note.getFormat(), note.getCreatedAt()))
			.toList();
	}

	/** {@code GET /api/v1/timeline}: {@code from}/{@code to} keep dated items whose period overlaps them. */
	public TimelineView timeline(OwnerId owner, LocalDate from, LocalDate to, UUID goalId, NodeType nodeType) {
		if (from != null && to != null && from.isAfter(to)) {
			throw AtlasException.validation("to", "InvalidRange", "must not be before from");
		}
		List<GoalState> states = goalId == null ? states(owner, VISIBLE)
				: loader.loadAll(goals.findByOwnerIdAndIdIn(owner.value(), List.of(goalId)));
		List<TimelineView.Item> dated = new ArrayList<>();
		List<TimelineView.Item> undated = new ArrayList<>();
		for (GoalState state : states) {
			Goal goal = state.goal();
			GoalTree tree = state.tree();
			if (nodeType == null) {
				add(new TimelineView.Item(goal.getId(), goal.getTitle(), null, null, null, goal.getTitle(),
						goal.getStatus().name(), state.primaryAreaKey(), goal.getTargetDate(), tree.goalProgress()),
						from, to, dated, undated);
			}
			for (GoalNode node : tree.nodesInTreeOrder()) {
				if (nodeType != null && node.getNodeType() != nodeType) {
					continue;
				}
				add(new TimelineView.Item(goal.getId(), goal.getTitle(), node.getId(), node.getParentId(),
						node.getNodeType(), node.getTitle(), node.getStatus().name(), state.primaryAreaKey(),
						node.getDueDate(), tree.nodeProgress(node)), from, to, dated, undated);
			}
		}
		dated.sort(Comparator.comparing((TimelineView.Item item) -> item.date().earliestDay())
			.thenComparing(item -> item.date().latestDay()));
		return new TimelineView(Stream.concat(dated.stream(), undated.stream()).toList());
	}

	private static void add(TimelineView.Item item, LocalDate from, LocalDate to, List<TimelineView.Item> dated,
			List<TimelineView.Item> undated) {
		PlannedDate date = item.date();
		if (date == null) {
			undated.add(item);
		}
		else if ((from == null || !date.latestDay().isBefore(from))
				&& (to == null || !date.earliestDay().isAfter(to))) {
			dated.add(item);
		}
	}

	/**
	 * {@code GET /api/v1/rewards} over the non-archived goals: earned rewards (newest first), planned rewards (plan
	 * order), redeemed rewards (newest first); achieved Waypoints newest first.
	 */
	public RewardOverviewView rewards(OwnerId owner) {
		List<RewardOverviewView.Item> earned = new ArrayList<>();
		List<RewardOverviewView.Item> planned = new ArrayList<>();
		List<RewardOverviewView.Item> redeemed = new ArrayList<>();
		List<RewardOverviewView.AchievedWaypoint> waypoints = new ArrayList<>();
		for (GoalState state : states(owner, VISIBLE)) {
			Goal goal = state.goal();
			state.goalReward()
				.ifPresent(reward -> sort(item(goal.getId(), null, goal.getTitle(), state, reward), earned, planned,
						redeemed));
			for (GoalNode node : state.tree().nodesInTreeOrder()) {
				state.nodeReward(node.getId())
					.ifPresent(reward -> sort(item(goal.getId(), node.getId(), node.getTitle(), state, reward),
							earned, planned, redeemed));
				if (node.getNodeType().isWaypoint() && node.getStatus() == NodeStatus.COMPLETED) {
					waypoints.add(new RewardOverviewView.AchievedWaypoint(goal.getId(), node.getId(), node.getTitle(),
							state.primaryAreaKey(), node.getCompletedAt(), state.tree().nodeProgress(node)));
				}
			}
		}
		Comparator<Instant> newestFirst = Comparator.nullsLast(Comparator.reverseOrder());
		earned.sort(Comparator.comparing(RewardOverviewView.Item::earnedAt, newestFirst));
		redeemed.sort(Comparator.comparing(RewardOverviewView.Item::redeemedAt, newestFirst));
		waypoints.sort(Comparator.comparing(RewardOverviewView.AchievedWaypoint::completedAt, newestFirst));
		List<RewardOverviewView.Item> all = Stream.of(earned, planned, redeemed).flatMap(List::stream).toList();
		return new RewardOverviewView(
				new RewardOverviewView.Counts(earned.size(), planned.size(), redeemed.size()), all, waypoints);
	}

	private static RewardOverviewView.Item item(UUID goalId, UUID nodeId, String sourceTitle, GoalState state,
			Reward reward) {
		return new RewardOverviewView.Item(goalId, nodeId, sourceTitle, state.primaryAreaKey(),
				reward.getDescription(), reward.getStatus(), reward.getEarnedAt(), reward.getRedeemedAt());
	}

	private static void sort(RewardOverviewView.Item item, List<RewardOverviewView.Item> earned,
			List<RewardOverviewView.Item> planned, List<RewardOverviewView.Item> redeemed) {
		(item.status() == RewardStatus.EARNED ? earned : item.status() == RewardStatus.PLANNED ? planned : redeemed)
			.add(item);
	}

	private List<GoalState> states(OwnerId owner, Set<GoalStatus> statuses) {
		if (statuses.isEmpty()) {
			return List.of();
		}
		List<Goal> found = new ArrayList<>(goals.findByOwnerIdAndStatusIn(owner.value(), statuses));
		found.sort(PLAN_ORDER);
		return loader.loadAll(found);
	}

	private static GoalSnapshot snapshot(GoalState state) {
		Goal goal = state.goal();
		GoalTree tree = state.tree();
		List<NodeSnapshot> nodes = tree.nodesInTreeOrder().stream().map(node -> node(state, node)).toList();
		NodeSnapshot next = tree.nextAvailable()
			.flatMap(node -> nodes.stream().filter(candidate -> candidate.id().equals(node.getId())).findFirst())
			.orElse(null);
		return new GoalSnapshot(goal.getId(), goal.getTitle(), goal.getStatus(), state.primaryAreaKey(),
				state.secondaryAreas()
					.stream()
					.map(area -> new AreaShare(area.areaKey(), area.weight()))
					.toList(),
				goal.getTargetDate(), goal.getCreatedAt(), tree.goalProgress(), next,
				state.goalReward().map(Reward::summary).orElse(null), nodes, goal.getExpectedWeeklyEffortMinutes());
	}

	private static NodeSnapshot node(GoalState state, GoalNode node) {
		GoalTree tree = state.tree();
		return new NodeSnapshot(node.getId(), node.getParentId(), tree.depth(node.getId()), node.getNodeType(),
				node.getTitle(), node.getStatus(), node.getDueDate(), tree.availability(node).state(),
				tree.nodeProgress(node), state.nodeReward(node.getId()).map(Reward::summary).orElse(null),
				node.getCompletedAt(), node.getUpdatedAt());
	}

}
