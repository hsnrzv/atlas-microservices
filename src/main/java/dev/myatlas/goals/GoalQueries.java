package dev.myatlas.goals;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.time.PlannedDate;

/**
 * Published read API of the goals module (BE-3.70) for read models in other modules, e.g. the dashboard (B-13).
 * Progress, availability and the next node are computed exactly as for the goal endpoints.
 */
public interface GoalQueries {

	/**
	 * The owner's goals with one of the given statuses, ordered by target date (undated last), then creation; each
	 * with its whole tree in tree order.
	 */
	List<GoalSnapshot> snapshots(OwnerId owner, Set<GoalStatus> statuses);

	/** The owner's goal, or empty if it does not exist or belongs to someone else. */
	Optional<GoalRef> goal(OwnerId owner, UUID goalId);

	/** Whether the node exists in the owner's goal. */
	boolean hasNode(OwnerId owner, UUID goalId, UUID nodeId);

	/**
	 * The notes on the owner's given goals and their nodes, oldest first; ids of other owners' goals are ignored. For
	 * exports that include notes only on the owner's explicit request (Phase 7).
	 */
	List<NoteSnapshot> notes(OwnerId owner, Collection<UUID> goalIds);

	/** A goal reference for modules that store goal ids (finance, capacity and the domain extensions). */
	record GoalRef(UUID id, String title, GoalStatus status, Integer expectedWeeklyEffortMinutes) {
	}

	/** A goal with its derived values. */
	record GoalSnapshot(UUID id, String title, GoalStatus status, IkigaiAreaKey primaryAreaKey,
			List<AreaShare> secondaryAreas, PlannedDate targetDate, Instant createdAt, Progress progress,
			NodeSnapshot nextNode, GoalReward reward, List<NodeSnapshot> nodes, Integer expectedWeeklyEffortMinutes) {
	}

	/** A secondary Life Dimension assignment; {@code weight} {@code null} means 1. */
	record AreaShare(IkigaiAreaKey areaKey, BigDecimal weight) {
	}

	/** A node with its derived availability and progress; {@code depth} 1 is top level. */
	record NodeSnapshot(UUID id, UUID parentId, int depth, NodeType nodeType, String title, NodeStatus status,
			PlannedDate dueDate, AvailabilityState availability, Progress progress, GoalReward reward,
			Instant completedAt, Instant updatedAt) {
	}

	/** A note on a goal ({@code nodeId} {@code null}) or node; Markdown is raw and sanitised when rendered. */
	record NoteSnapshot(UUID id, UUID goalId, UUID nodeId, String body, NoteFormat format, Instant createdAt) {
	}

}
