package dev.myatlas.goals.application;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.persistence.EntityManager;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.goals.GoalDependencyChanged;
import dev.myatlas.goals.GoalNodeRef;
import dev.myatlas.goals.GoalNodesDeleted;
import dev.myatlas.goals.NodeStatus;
import dev.myatlas.goals.ProgressPolicy;
import dev.myatlas.goals.domain.Goal;
import dev.myatlas.goals.domain.GoalBounds;
import dev.myatlas.goals.domain.GoalNode;
import dev.myatlas.goals.domain.GoalNodeRepository;
import dev.myatlas.goals.domain.GoalTree;
import dev.myatlas.goals.domain.LockOverride;
import dev.myatlas.goals.domain.LockOverrideRepository;
import dev.myatlas.goals.domain.NodeDependency;
import dev.myatlas.goals.domain.NodeDependencyRepository;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.ErrorCode;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.time.PlannedDate;
import dev.myatlas.shared.web.ETags;

/** Goal-node use cases (API-CONTRACT §9.6, BE-3.31, BE-3.40, BE-3.41). Every tree write increments the goal version. */
@Service
@Transactional
public class NodeService {

	private final GoalNodeRepository nodes;

	private final NodeDependencyRepository dependencies;

	private final LockOverrideRepository overrides;

	private final GoalStateLoader loader;

	private final TreeWrites writes;

	private final ChangeLog changeLog;

	private final ApplicationEventPublisher events;

	private final EntityManager entityManager;

	private final Clock clock;

	NodeService(GoalNodeRepository nodes, NodeDependencyRepository dependencies, LockOverrideRepository overrides,
			GoalStateLoader loader, TreeWrites writes, ChangeLog changeLog, ApplicationEventPublisher events,
			EntityManager entityManager, Clock clock) {
		this.nodes = nodes;
		this.dependencies = dependencies;
		this.overrides = overrides;
		this.loader = loader;
		this.writes = writes;
		this.changeLog = changeLog;
		this.events = events;
		this.entityManager = entityManager;
		this.clock = clock;
	}

	/** A dependency and whether this request created it ({@code false}: it existed, {@code 200}). */
	public record DependencyResult(DependencyView dependency, boolean created) {
	}

	// ---- reads ----------------------------------------------------------------------------------------------

	@Transactional(readOnly = true)
	public GoalTreeView tree(OwnerId owner, UUID goalId) {
		return loader.load(owner, goalId).treeView();
	}

	@Transactional(readOnly = true)
	public NodeView get(OwnerId owner, UUID goalId, UUID nodeId) {
		GoalState state = loader.load(owner, goalId);
		return state.nodeView(node(state, nodeId));
	}

	@Transactional(readOnly = true)
	public NodeFocusView focus(OwnerId owner, UUID goalId, UUID nodeId) {
		GoalState state = loader.load(owner, goalId);
		GoalNode node = node(state, nodeId);
		List<GoalNodeRef> breadcrumbs = state.tree()
			.ancestors(nodeId)
			.stream()
			.map(ancestor -> new GoalNodeRef(ancestor.getId(), ancestor.getTitle()))
			.toList();
		return new NodeFocusView(state.nodeView(node), breadcrumbs,
				state.tree().children(nodeId).stream().map(state::nodeView).toList());
	}

	// ---- create, patch, move, delete ------------------------------------------------------------------------

	public NodeView create(OwnerId owner, UUID goalId, NodeCreateRequest request) {
		GoalState state = loader.load(owner, goalId);
		GoalTree tree = state.tree();
		UUID parentId = request.parentId();
		if (parentId != null && tree.find(parentId).isEmpty()) {
			throw AtlasException.notFound("Parent node");
		}
		if (tree.size() >= GoalBounds.MAX_NODES) {
			throw tooLarge("A goal holds at most " + GoalBounds.MAX_NODES + " nodes.");
		}
		if (tree.depth(parentId) + 1 > GoalBounds.MAX_DEPTH) {
			throw tooLarge("A goal tree is at most " + GoalBounds.MAX_DEPTH + " levels deep.");
		}
		ProgressPolicy policy = request.progressPolicy() == null ? ProgressPolicy.DERIVED : request.progressPolicy();
		GoalService.requireDateOrder(request.startDate(), request.dueDate(), "dueDate");
		GoalService.requireManualPolicy(policy, request.manualProgressPercent());
		Instant now = clock.instant();
		int sortOrder = tree.children(parentId).stream().mapToInt(GoalNode::getSortOrder).max().orElse(-1) + 1;
		GoalNode node = new GoalNode(goalId, parentId, request.nodeType(), request.title().strip(), sortOrder, now);
		node.setOutcome(request.outcome());
		node.setDescription(request.description());
		node.setStartDate(request.startDate());
		node.setDueDate(request.dueDate());
		node.setEffortEstimateMinutes(request.effortEstimateMinutes());
		if (request.progressWeight() != null) {
			node.setProgressWeight(request.progressWeight());
		}
		node.setProgress(policy, request.manualProgressPercent());
		nodes.saveAndFlush(node);
		changeLog.record(owner, goalId, node.getId(), "NODE_CREATED", now, "nodeType", node.getNodeType(), "title",
				node.getTitle(), "parentId", parentId);
		return finish(owner, state.goal(), node.getId(), now);
	}

	public NodeView patch(OwnerId owner, UUID goalId, UUID nodeId, String ifMatch, NodePatch patch) {
		GoalState state = loader.load(owner, goalId);
		GoalNode node = node(state, nodeId);
		ETags.requireMatch(ifMatch, node.getVersion());
		validate(patch);
		if (patch.isEmpty()) {
			return state.nodeView(node);
		}
		if (patch.has("status") && node.getStatus() == NodeStatus.COMPLETED) {
			throw AtlasException.of(ErrorCode.INVALID_STATUS_TRANSITION,
					"A completed node is changed with POST …/reopen first.");
		}
		Instant now = clock.instant();
		PlannedDate start = patch.has("startDate") ? patch.getStartDate() : node.getStartDate();
		PlannedDate due = patch.has("dueDate") ? patch.getDueDate() : node.getDueDate();
		GoalService.requireDateOrder(start, due, patch.has("dueDate") ? "dueDate" : "startDate");
		ProgressPolicy policy = patch.has("progressPolicy") ? patch.getProgressPolicy() : node.getProgressPolicy();
		BigDecimal manual = patch.has("manualProgressPercent") ? patch.getManualProgressPercent()
				: policy == ProgressPolicy.MANUAL ? node.getManualProgressPercent() : null;
		GoalService.requireManualPolicy(policy, manual);

		if (patch.has("parentId") || patch.has("sortOrder")) {
			move(owner, state.tree(), node, patch, now);
		}
		if (patch.has("title")) {
			node.setTitle(patch.getTitle().strip());
		}
		if (patch.has("outcome")) {
			node.setOutcome(patch.getOutcome());
		}
		if (patch.has("description")) {
			node.setDescription(patch.getDescription());
		}
		if (patch.has("nodeType")) {
			node.setNodeType(patch.getNodeType());
		}
		if (patch.has("effortEstimateMinutes")) {
			node.setEffortEstimateMinutes(patch.getEffortEstimateMinutes());
		}
		if (patch.has("progressWeight")) {
			node.setProgressWeight(patch.getProgressWeight());
		}
		if (!Objects.equals(start, node.getStartDate()) || !Objects.equals(due, node.getDueDate())) {
			changeLog.record(owner, goalId, nodeId, "NODE_DATES_CHANGED", now, "startDate", start, "dueDate", due);
			node.setStartDate(start);
			node.setDueDate(due);
		}
		node.setProgress(policy, manual);
		if (patch.has("status")) {
			writes.changeStatus(owner, state, node, patch.getStatus().toStatus(), now);
		}
		node.touch(now);
		nodes.flush();
		GoalState reloaded = loader.load(state.goal());
		GoalNode current = node(reloaded, nodeId);
		if (patch.has("status") && reloaded.tree().derivedStatus(current) != current.getStatus()) {
			throw contradictsSteps();
		}
		return finish(owner, reloaded, nodeId, now);
	}

	private void move(OwnerId owner, GoalTree tree, GoalNode node, NodePatch patch, Instant now) {
		UUID fromParent = node.getParentId();
		UUID toParent = patch.has("parentId") ? patch.getParentId() : fromParent;
		boolean parentChanged = !Objects.equals(fromParent, toParent);
		if (parentChanged) {
			if (toParent != null && tree.find(toParent).isEmpty()) {
				throw AtlasException.notFound("Parent node");
			}
			if (toParent != null && tree.isInSubtree(toParent, node.getId())) {
				throw AtlasException.rule("A node cannot be moved below itself.");
			}
			if (tree.depth(toParent) + tree.height(node.getId()) > GoalBounds.MAX_DEPTH) {
				throw tooLarge("A goal tree is at most " + GoalBounds.MAX_DEPTH + " levels deep.");
			}
		}
		List<GoalNode> siblings = new ArrayList<>(tree.children(toParent));
		siblings.removeIf(sibling -> sibling.getId().equals(node.getId()));
		int current = tree.children(toParent).indexOf(node);
		int position = patch.has("sortOrder") ? Math.min(patch.getSortOrder(), siblings.size())
				: parentChanged ? siblings.size() : current;
		if (!parentChanged && position == current) {
			return;
		}
		siblings.add(position, node);
		for (int i = 0; i < siblings.size(); i++) {
			GoalNode sibling = siblings.get(i);
			if (sibling == node) {
				sibling.place(toParent, i);
			}
			else if (sibling.getSortOrder() != i) {
				sibling.place(sibling.getParentId(), i);
			}
		}
		if (parentChanged) {
			List<GoalNode> previous = tree.children(fromParent)
				.stream()
				.filter(sibling -> !sibling.getId().equals(node.getId()))
				.toList();
			for (int i = 0; i < previous.size(); i++) {
				if (previous.get(i).getSortOrder() != i) {
					previous.get(i).place(fromParent, i);
				}
			}
		}
		changeLog.record(owner, node.getGoalId(), node.getId(), "NODE_MOVED", now, "fromParentId", fromParent,
				"toParentId", toParent, "sortOrder", position);
	}

	/** Deletes the node with its subtree; its dependencies, overrides, rewards and notes go with it. */
	public void delete(OwnerId owner, UUID goalId, UUID nodeId, String ifMatch, boolean cascade) {
		GoalState state = loader.load(owner, goalId);
		GoalNode node = node(state, nodeId);
		ETags.requireMatch(ifMatch, node.getVersion());
		int descendants = state.tree().subtree(nodeId).size() - 1;
		if (descendants > 0 && !cascade) {
			throw AtlasException.of(ErrorCode.NODE_HAS_CHILDREN,
					"The node has " + descendants + " descendants; repeat with ?cascade=true to delete them too.");
		}
		Instant now = clock.instant();
		changeLog.record(owner, goalId, nodeId, "NODE_DELETED", now, "title", node.getTitle(), "nodeType",
				node.getNodeType(), "descendants", descendants);
		Set<UUID> deleted = state.tree()
			.subtree(nodeId)
			.stream()
			.map(GoalNode::getId)
			.collect(Collectors.toUnmodifiableSet());
		events.publishEvent(new GoalNodesDeleted(owner, goalId, deleted));
		nodes.delete(node);
		nodes.flush();
		entityManager.clear();
		Goal goal = loader.goal(owner, goalId);
		GoalState reloaded = loader.load(goal);
		writes.finish(owner, reloaded, now);
		nodes.flush();
	}

	// ---- complete and reopen --------------------------------------------------------------------------------

	/** Completes a node; state-idempotent (BE-3.41). */
	public NodeView complete(OwnerId owner, UUID goalId, UUID nodeId, String ifMatch) {
		GoalState state = loader.load(owner, goalId);
		GoalNode node = node(state, nodeId);
		if (node.getStatus() == NodeStatus.COMPLETED) {
			return state.nodeView(node);
		}
		ETags.checkIfPresent(ifMatch, node.getVersion());
		if (state.tree().isLocked(node)) {
			throw AtlasException.of(ErrorCode.NODE_LOCKED,
					"Complete the prerequisites first or override the lock with a reason.");
		}
		if (state.tree().hasOpenCountedDescendants(nodeId)) {
			throw AtlasException.of(ErrorCode.INVALID_STATUS_TRANSITION,
					"A node is complete when all its counted Steps are complete.");
		}
		Instant now = clock.instant();
		writes.changeStatus(owner, state, node, NodeStatus.COMPLETED, now);
		return finish(owner, state, nodeId, now);
	}

	/** Reopens a completed node: {@code IN_PROGRESS}; an earned reward returns to {@code PLANNED} (FQ-10). */
	public NodeView reopen(OwnerId owner, UUID goalId, UUID nodeId, String ifMatch) {
		GoalState state = loader.load(owner, goalId);
		GoalNode node = node(state, nodeId);
		ETags.checkIfPresent(ifMatch, node.getVersion());
		if (node.getStatus() != NodeStatus.COMPLETED) {
			throw AtlasException.of(ErrorCode.INVALID_STATUS_TRANSITION, "Only a completed node can be reopened.");
		}
		Instant now = clock.instant();
		writes.changeStatus(owner, state, node, NodeStatus.IN_PROGRESS, now);
		if (state.tree().derivedStatus(node) != NodeStatus.IN_PROGRESS) {
			throw contradictsSteps();
		}
		return finish(owner, state, nodeId, now);
	}

	// ---- dependencies ---------------------------------------------------------------------------------------

	@Transactional(readOnly = true)
	public List<DependencyView> dependencies(OwnerId owner, UUID goalId) {
		return loader.load(owner, goalId).tree().dependencies().stream().map(DependencyView::of).toList();
	}

	public DependencyResult addDependency(OwnerId owner, UUID goalId, DependencyRequest request) {
		GoalState state = loader.load(owner, goalId);
		GoalTree tree = state.tree();
		UUID prerequisite = request.prerequisiteNodeId();
		UUID dependent = request.dependentNodeId();
		requireInGoal(owner, tree, goalId, prerequisite);
		requireInGoal(owner, tree, goalId, dependent);
		Optional<NodeDependency> existing = tree.dependencies()
			.stream()
			.filter(edge -> edge.getPrerequisiteNodeId().equals(prerequisite)
					&& edge.getDependentNodeId().equals(dependent))
			.findFirst();
		if (existing.isPresent()) {
			return new DependencyResult(DependencyView.of(existing.get()), false);
		}
		if (tree.wouldCreateCycle(prerequisite, dependent)) {
			throw AtlasException.of(ErrorCode.DEPENDENCY_CYCLE,
					"The dependency would make a node wait for itself, directly or indirectly.");
		}
		Instant now = clock.instant();
		NodeDependency edge = dependencies.saveAndFlush(new NodeDependency(goalId, prerequisite, dependent, now));
		changeLog.record(owner, goalId, dependent, "DEPENDENCY_ADDED", now, "prerequisiteNodeId", prerequisite,
				"dependentNodeId", dependent);
		dependencyChanged(owner, state, now);
		return new DependencyResult(DependencyView.of(edge), true);
	}

	public void removeDependency(OwnerId owner, UUID goalId, UUID dependencyId) {
		GoalState state = loader.load(owner, goalId);
		NodeDependency edge = dependencies.findByIdAndGoalId(dependencyId, goalId)
			.orElseThrow(() -> AtlasException.notFound("Dependency"));
		Instant now = clock.instant();
		dependencies.delete(edge);
		changeLog.record(owner, goalId, edge.getDependentNodeId(), "DEPENDENCY_REMOVED", now, "prerequisiteNodeId",
				edge.getPrerequisiteNodeId(), "dependentNodeId", edge.getDependentNodeId());
		dependencyChanged(owner, state, now);
	}

	public NodeView unlockCondition(OwnerId owner, UUID goalId, UUID nodeId, String ifMatch,
			UnlockConditionRequest request) {
		GoalState state = loader.load(owner, goalId);
		GoalNode node = node(state, nodeId);
		ETags.checkIfPresent(ifMatch, node.getVersion());
		Instant now = clock.instant();
		if (node.getUnlockCondition() != request.unlockCondition()) {
			changeLog.record(owner, goalId, nodeId, "UNLOCK_CONDITION_CHANGED", now, "from",
					node.getUnlockCondition(), "to", request.unlockCondition());
			node.setUnlockCondition(request.unlockCondition());
			node.touch(now);
			dependencyChanged(owner, state, now);
		}
		return view(state, nodeId);
	}

	/** Sets (or replaces) the manual override of the node's lock; the reason is audited. */
	public NodeView overrideLock(OwnerId owner, UUID goalId, UUID nodeId, String ifMatch, LockOverrideRequest request) {
		GoalState state = loader.load(owner, goalId);
		GoalNode node = node(state, nodeId);
		ETags.checkIfPresent(ifMatch, node.getVersion());
		Instant now = clock.instant();
		overrides.findByNodeIdAndRevokedAtIsNull(nodeId).ifPresent(active -> {
			active.revoke(now);
			overrides.flush();
		});
		String reason = request.reason().strip();
		overrides.saveAndFlush(new LockOverride(goalId, nodeId, reason, now));
		changeLog.record(owner, goalId, nodeId, "LOCK_OVERRIDDEN", now, "reason", reason);
		node.touch(now);
		dependencyChanged(owner, state, now);
		return view(loader.load(state.goal()), nodeId);
	}

	public NodeView revokeLockOverride(OwnerId owner, UUID goalId, UUID nodeId, String ifMatch) {
		GoalState state = loader.load(owner, goalId);
		GoalNode node = node(state, nodeId);
		ETags.checkIfPresent(ifMatch, node.getVersion());
		Optional<LockOverride> active = overrides.findByNodeIdAndRevokedAtIsNull(nodeId);
		if (active.isEmpty()) {
			return state.nodeView(node);
		}
		Instant now = clock.instant();
		active.get().revoke(now);
		changeLog.record(owner, goalId, nodeId, "LOCK_OVERRIDE_REVOKED", now);
		node.touch(now);
		dependencyChanged(owner, state, now);
		return view(loader.load(state.goal()), nodeId);
	}

	// ---- helpers ------------------------------------------------------------------------------------------

	private void dependencyChanged(OwnerId owner, GoalState state, Instant now) {
		state.goal().touch(now);
		events.publishEvent(new GoalDependencyChanged(owner, state.goal().getId()));
	}

	private void requireInGoal(OwnerId owner, GoalTree tree, UUID goalId, UUID nodeId) {
		if (tree.find(nodeId).isPresent()) {
			return;
		}
		Optional<UUID> otherGoal = nodes.findGoalIdOfOwnedNode(nodeId, owner.value());
		if (otherGoal.isPresent() && !otherGoal.get().equals(goalId)) {
			throw AtlasException.of(ErrorCode.CROSS_GOAL_DEPENDENCY,
					"Dependencies connect nodes of the same goal; use a goal link (DEPENDS_ON) between goals.");
		}
		throw AtlasException.notFound("Node");
	}

	/** Reloads the tree, derives Waypoint statuses, increments the goal version and maps the node. */
	private NodeView finish(OwnerId owner, Goal goal, UUID nodeId, Instant now) {
		return finish(owner, loader.load(goal), nodeId, now);
	}

	private NodeView finish(OwnerId owner, GoalState state, UUID nodeId, Instant now) {
		writes.finish(owner, state, now);
		return view(state, nodeId);
	}

	private NodeView view(GoalState state, UUID nodeId) {
		nodes.flush();
		return state.nodeView(node(state, nodeId));
	}

	static GoalNode node(GoalState state, UUID nodeId) {
		return state.tree().find(nodeId).orElseThrow(() -> AtlasException.notFound("Node"));
	}

	private static void validate(NodePatch patch) {
		List<FieldViolation> errors = new ArrayList<>();
		notNull(patch, "title", patch.getTitle(), errors);
		notNull(patch, "nodeType", patch.getNodeType(), errors);
		notNull(patch, "status", patch.getStatus(), errors);
		notNull(patch, "progressWeight", patch.getProgressWeight(), errors);
		notNull(patch, "progressPolicy", patch.getProgressPolicy(), errors);
		notNull(patch, "sortOrder", patch.getSortOrder(), errors);
		if (patch.has("title") && patch.getTitle() != null && patch.getTitle().isBlank()) {
			errors.add(FieldViolation.of("title", "NotBlank", "must not be blank"));
		}
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
	}

	private static void notNull(NodePatch patch, String field, Object value, List<FieldViolation> errors) {
		if (patch.has(field) && value == null) {
			errors.add(FieldViolation.of(field, "NotNull", "must not be null"));
		}
	}

	private static AtlasException tooLarge(String detail) {
		return AtlasException.of(ErrorCode.GOAL_TOO_LARGE, detail);
	}

	private static AtlasException contradictsSteps() {
		return AtlasException.of(ErrorCode.INVALID_STATUS_TRANSITION,
				"A Waypoint with Steps follows them (FQ-18); change the Steps instead.");
	}

}
