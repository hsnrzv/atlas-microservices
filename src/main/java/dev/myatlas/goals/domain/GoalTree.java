package dev.myatlas.goals.domain;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import dev.myatlas.goals.AvailabilityState;
import dev.myatlas.goals.ExcludedNode;
import dev.myatlas.goals.GoalStatus;
import dev.myatlas.goals.NodeStatus;
import dev.myatlas.goals.Progress;
import dev.myatlas.goals.ProgressPolicy;

/**
 * One goal with its whole node tree, dependencies and active lock overrides, and the rules computed from them
 * (pure domain logic, no I/O):
 * <ul>
 * <li>progress (PLAN-DATABASE §8.1): hierarchical weighted average over counted children, skipped and cancelled
 * nodes excluded, {@code MANUAL} percentages, {@code null} when there is nothing to measure;</li>
 * <li>availability (§8.2): {@code ALL}/{@code ANY} prerequisites, skipped and cancelled prerequisites satisfy,
 * overrides;</li>
 * <li>Waypoint statuses that follow their Steps (§8.1 rule 8, FQ-18);</li>
 * <li>structure checks: depth, subtrees, dependency cycles.</li>
 * </ul>
 * A goal has at most {@link GoalBounds#MAX_NODES} nodes, so everything is computed in memory on each request.
 */
public final class GoalTree {

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	private static final MathContext PRECISION = MathContext.DECIMAL64;

	private static final Comparator<GoalNode> SIBLING_ORDER = Comparator.comparingInt(GoalNode::getSortOrder)
		.thenComparing(GoalNode::getCreatedAt)
		.thenComparing(GoalNode::getId);

	private final Goal goal;

	private final Map<UUID, GoalNode> byId = new LinkedHashMap<>();

	private final Map<UUID, List<GoalNode>> children = new HashMap<>();

	private final List<NodeDependency> dependencies;

	private final Map<UUID, List<NodeDependency>> prerequisitesOf = new HashMap<>();

	private final Map<UUID, List<NodeDependency>> dependentsOf = new HashMap<>();

	private final Map<UUID, LockOverride> overrides = new HashMap<>();

	private final Map<UUID, Optional<BigDecimal>> values = new HashMap<>();

	private final List<GoalNode> treeOrder = new ArrayList<>();

	private final Map<UUID, Integer> depths = new HashMap<>();

	public GoalTree(Goal goal, Collection<GoalNode> nodes, Collection<NodeDependency> dependencies,
			Collection<LockOverride> overrides) {
		this.goal = goal;
		nodes.forEach(node -> byId.put(node.getId(), node));
		for (GoalNode node : nodes) {
			UUID parent = node.getParentId() != null && byId.containsKey(node.getParentId()) ? node.getParentId()
					: null;
			children.computeIfAbsent(parent, key -> new ArrayList<>()).add(node);
		}
		children.values().forEach(list -> list.sort(SIBLING_ORDER));
		this.dependencies = dependencies.stream()
			.filter(edge -> byId.containsKey(edge.getPrerequisiteNodeId())
					&& byId.containsKey(edge.getDependentNodeId()))
			.toList();
		for (NodeDependency edge : this.dependencies) {
			prerequisitesOf.computeIfAbsent(edge.getDependentNodeId(), key -> new ArrayList<>()).add(edge);
			dependentsOf.computeIfAbsent(edge.getPrerequisiteNodeId(), key -> new ArrayList<>()).add(edge);
		}
		overrides.stream()
			.filter(LockOverride::isActive)
			.filter(override -> byId.containsKey(override.getNodeId()))
			.forEach(override -> this.overrides.put(override.getNodeId(), override));
		visit(null, 1);
	}

	private void visit(UUID parentId, int depth) {
		for (GoalNode child : children(parentId)) {
			treeOrder.add(child);
			depths.put(child.getId(), depth);
			visit(child.getId(), depth + 1);
		}
	}

	public Goal goal() {
		return goal;
	}

	public int size() {
		return byId.size();
	}

	public Optional<GoalNode> find(UUID nodeId) {
		return Optional.ofNullable(nodeId == null ? null : byId.get(nodeId));
	}

	/** All nodes, depth first, siblings by {@code sortOrder}. */
	public List<GoalNode> nodesInTreeOrder() {
		return List.copyOf(treeOrder);
	}

	/** Direct children in order; {@code null} for the top level. */
	public List<GoalNode> children(UUID parentId) {
		return children.getOrDefault(parentId, List.of());
	}

	public List<NodeDependency> dependencies() {
		return dependencies;
	}

	public Optional<LockOverride> activeOverride(UUID nodeId) {
		return Optional.ofNullable(overrides.get(nodeId));
	}

	/** Top-level nodes have depth 1. */
	public int depth(UUID nodeId) {
		return depths.getOrDefault(nodeId, 0);
	}

	/** Levels of the subtree rooted at the node (a leaf has height 1). */
	public int height(UUID nodeId) {
		int below = 0;
		for (GoalNode child : children(nodeId)) {
			below = Math.max(below, height(child.getId()));
		}
		return below + 1;
	}

	/** The node and all its descendants. */
	public List<GoalNode> subtree(UUID rootId) {
		List<GoalNode> result = new ArrayList<>();
		find(rootId).ifPresent(root -> collect(root, result));
		return result;
	}

	private void collect(GoalNode node, List<GoalNode> into) {
		into.add(node);
		children(node.getId()).forEach(child -> collect(child, into));
	}

	public boolean isInSubtree(UUID candidateId, UUID rootId) {
		for (UUID current = candidateId; current != null; current = parentOf(current)) {
			if (current.equals(rootId)) {
				return true;
			}
		}
		return false;
	}

	private UUID parentOf(UUID nodeId) {
		GoalNode node = byId.get(nodeId);
		return node == null ? null : node.getParentId();
	}

	/** Ancestors from the top level down to the direct parent (breadcrumbs). */
	public List<GoalNode> ancestors(UUID nodeId) {
		Deque<GoalNode> path = new ArrayDeque<>();
		for (UUID current = parentOf(nodeId); current != null && byId.containsKey(current); current = parentOf(
				current)) {
			path.addFirst(byId.get(current));
		}
		return List.copyOf(path);
	}

	/** {@code true} if adding {@code prerequisite → dependent} would close a cycle (PLAN-DATABASE §8.2). */
	public boolean wouldCreateCycle(UUID prerequisiteId, UUID dependentId) {
		if (prerequisiteId.equals(dependentId)) {
			return true;
		}
		Set<UUID> seen = new HashSet<>();
		Deque<UUID> open = new ArrayDeque<>(List.of(dependentId));
		while (!open.isEmpty()) {
			UUID current = open.pop();
			if (current.equals(prerequisiteId)) {
				return true;
			}
			if (seen.add(current)) {
				dependentsOf.getOrDefault(current, List.of())
					.forEach(edge -> open.push(edge.getDependentNodeId()));
			}
		}
		return false;
	}

	// ---- availability ------------------------------------------------------------------------------------

	/** Derived lock state; {@code blockers} are the unsatisfied prerequisites while the node is locked. */
	public record Availability(AvailabilityState state, List<GoalNode> blockers, LockOverride override) {
	}

	public Availability availability(GoalNode node) {
		List<GoalNode> prerequisites = prerequisitesOf.getOrDefault(node.getId(), List.of())
			.stream()
			.map(edge -> byId.get(edge.getPrerequisiteNodeId()))
			.toList();
		List<GoalNode> open = prerequisites.stream().filter(p -> !p.getStatus().satisfiesDependency()).toList();
		boolean locked = node.getUnlockCondition() == UnlockCondition.ALL ? !open.isEmpty()
				: !prerequisites.isEmpty() && open.size() == prerequisites.size();
		LockOverride override = overrides.get(node.getId());
		if (!locked) {
			return new Availability(AvailabilityState.AVAILABLE, List.of(), override);
		}
		return new Availability(override == null ? AvailabilityState.LOCKED : AvailabilityState.OVERRIDDEN, open,
				override);
	}

	public boolean isLocked(GoalNode node) {
		return availability(node).state() == AvailabilityState.LOCKED;
	}

	/**
	 * The goal's next node (FQ-1): the first open top-level Waypoint in plan order that is not locked, else the first
	 * open one; goals with Steps only fall back to their open top-level Steps.
	 */
	public Optional<GoalNode> nextAvailable() {
		List<GoalNode> open = children(null).stream().filter(node -> !node.getStatus().satisfiesDependency()).toList();
		List<GoalNode> waypoints = open.stream().filter(node -> node.getNodeType().isWaypoint()).toList();
		List<GoalNode> candidates = waypoints.isEmpty() ? open : waypoints;
		return candidates.stream()
			.filter(node -> !isLocked(node))
			.findFirst()
			.or(() -> candidates.stream().findFirst());
	}

	/** Completed Waypoints (FQ-3). */
	public int achievedWaypoints() {
		return (int) byId.values()
			.stream()
			.filter(node -> node.getNodeType().isWaypoint() && node.getStatus() == NodeStatus.COMPLETED)
			.count();
	}

	// ---- Waypoint status (FQ-18) -------------------------------------------------------------------------

	public record StatusChange(GoalNode node, NodeStatus from, NodeStatus to) {
	}

	/**
	 * The status a node must have: a Waypoint with counted children follows them; everything else keeps its stored
	 * status.
	 */
	public NodeStatus derivedStatus(GoalNode node) {
		NodeStatus stored = node.getStatus();
		if (!node.getNodeType().isWaypoint() || stored.isExcluded()) {
			return stored;
		}
		List<GoalNode> counted = countedChildren(node.getId());
		if (counted.isEmpty()) {
			return stored;
		}
		if (counted.stream().allMatch(child -> child.getStatus() == NodeStatus.COMPLETED)) {
			return NodeStatus.COMPLETED;
		}
		if (counted.stream()
			.anyMatch(child -> child.getStatus() == NodeStatus.IN_PROGRESS
					|| child.getStatus() == NodeStatus.COMPLETED)) {
			return NodeStatus.IN_PROGRESS;
		}
		return stored == NodeStatus.COMPLETED ? NodeStatus.NOT_STARTED : stored;
	}

	/** Forgets cached progress values after node statuses or policies were changed in place. */
	public void invalidate() {
		values.clear();
	}

	/** Applies {@link #derivedStatus} bottom-up and returns what changed (for the change log and rewards). */
	public List<StatusChange> deriveWaypointStatuses(Instant now) {
		List<StatusChange> changes = new ArrayList<>();
		derive(null, now, changes);
		if (!changes.isEmpty()) {
			values.clear();
		}
		return changes;
	}

	private void derive(UUID parentId, Instant now, List<StatusChange> changes) {
		for (GoalNode child : children(parentId)) {
			derive(child.getId(), now, changes);
			NodeStatus target = derivedStatus(child);
			if (target != child.getStatus()) {
				changes.add(new StatusChange(child, child.getStatus(), target));
				child.changeStatus(target, now);
			}
		}
	}

	/** {@code true} if a counted descendant is not completed (PLAN-DATABASE §8.1 rule 7). */
	public boolean hasOpenCountedDescendants(UUID nodeId) {
		for (GoalNode child : countedChildren(nodeId)) {
			if (child.getStatus() != NodeStatus.COMPLETED || hasOpenCountedDescendants(child.getId())) {
				return true;
			}
		}
		return false;
	}

	private List<GoalNode> countedChildren(UUID nodeId) {
		return children(nodeId).stream().filter(child -> !child.getStatus().isExcluded()).toList();
	}

	// ---- progress (PLAN-DATABASE §8.1) --------------------------------------------------------------------

	/** Progress of the goal, or {@code null} when there is nothing to measure. */
	public Progress goalProgress() {
		if (goal.getProgressPolicy() == ProgressPolicy.MANUAL) {
			return manual(goal.getManualProgressPercent(), goal.getStatus() == GoalStatus.COMPLETED);
		}
		Ratio ratio = ratio(children(null));
		if (ratio == null) {
			return goal.getStatus() == GoalStatus.COMPLETED
					? new Progress(percent(BigDecimal.ONE, BigDecimal.ONE), ProgressPolicy.DERIVED, null, null,
							excludedBelow(null))
					: null;
		}
		return derived(ratio, excludedBelow(null));
	}

	/**
	 * Progress of a node: its manual percentage, or the weighted average of its counted children; {@code null} for a
	 * leaf with the {@code DERIVED} policy (its status says it all) and when nothing below is measurable.
	 */
	public Progress nodeProgress(GoalNode node) {
		if (node.getProgressPolicy() == ProgressPolicy.MANUAL) {
			return manual(node.getManualProgressPercent(), node.getStatus() == NodeStatus.COMPLETED);
		}
		List<GoalNode> kids = children(node.getId());
		if (kids.isEmpty()) {
			return null;
		}
		Ratio ratio = ratio(kids);
		return ratio == null ? null : derived(ratio, excludedBelow(node.getId()));
	}

	/** The fraction a node contributes to its parent, or empty if it is excluded (rules 1–5). */
	public Optional<BigDecimal> contribution(GoalNode node) {
		Optional<BigDecimal> cached = values.get(node.getId());
		if (cached != null) {
			return cached;
		}
		Optional<BigDecimal> value = computeContribution(node);
		values.put(node.getId(), value);
		return value;
	}

	private Optional<BigDecimal> computeContribution(GoalNode node) {
		if (node.getStatus().isExcluded()) {
			return Optional.empty();
		}
		if (node.getStatus() == NodeStatus.COMPLETED) {
			return Optional.of(BigDecimal.ONE);
		}
		if (node.getProgressPolicy() == ProgressPolicy.MANUAL) {
			BigDecimal manual = node.getManualProgressPercent() == null ? BigDecimal.ZERO
					: node.getManualProgressPercent();
			return Optional.of(manual.divide(HUNDRED, PRECISION));
		}
		List<GoalNode> kids = children(node.getId());
		if (kids.isEmpty()) {
			return Optional.of(BigDecimal.ZERO);
		}
		Ratio ratio = ratio(kids);
		return ratio == null ? Optional.empty() : Optional.of(ratio.counted().divide(ratio.total(), PRECISION));
	}

	private record Ratio(BigDecimal counted, BigDecimal total) {
	}

	private Ratio ratio(List<GoalNode> siblings) {
		BigDecimal counted = BigDecimal.ZERO;
		BigDecimal total = BigDecimal.ZERO;
		for (GoalNode node : siblings) {
			Optional<BigDecimal> value = contribution(node);
			if (value.isPresent()) {
				BigDecimal weight = node.getProgressWeight();
				counted = counted.add(weight.multiply(value.get(), PRECISION));
				total = total.add(weight);
			}
		}
		return total.signum() == 0 ? null : new Ratio(counted, total);
	}

	/** The topmost skipped or cancelled nodes below a node ({@code null}: the whole goal), in tree order. */
	public List<ExcludedNode> excludedBelow(UUID parentId) {
		List<ExcludedNode> result = new ArrayList<>();
		collectExcluded(parentId, result);
		return result;
	}

	private void collectExcluded(UUID parentId, List<ExcludedNode> into) {
		for (GoalNode child : children(parentId)) {
			if (child.getStatus().isExcluded()) {
				into.add(new ExcludedNode(child.getId(), child.getTitle()));
			}
			else {
				collectExcluded(child.getId(), into);
			}
		}
	}

	private static Progress derived(Ratio ratio, List<ExcludedNode> excluded) {
		return new Progress(percent(ratio.counted(), ratio.total()), ProgressPolicy.DERIVED, weight(ratio.counted()),
				weight(ratio.total()), excluded);
	}

	private static Progress manual(BigDecimal manualPercent, boolean completed) {
		BigDecimal value = completed ? HUNDRED : manualPercent == null ? BigDecimal.ZERO : manualPercent;
		return new Progress(value.setScale(1, RoundingMode.HALF_EVEN), ProgressPolicy.MANUAL, null, null, List.of());
	}

	/** {@code counted / total} as a percentage with one decimal, rounded half-even (rule 6). */
	public static BigDecimal percent(BigDecimal counted, BigDecimal total) {
		return counted.multiply(HUNDRED).divide(total, 1, RoundingMode.HALF_EVEN);
	}

	private static BigDecimal weight(BigDecimal value) {
		BigDecimal rounded = value.setScale(3, RoundingMode.HALF_EVEN).stripTrailingZeros();
		return rounded.scale() < 0 ? rounded.setScale(0) : rounded;
	}

}
