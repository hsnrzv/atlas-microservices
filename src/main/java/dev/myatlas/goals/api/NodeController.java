package dev.myatlas.goals.api;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import dev.myatlas.goals.application.DependencyRequest;
import dev.myatlas.goals.application.DependencyView;
import dev.myatlas.goals.application.GoalCommands;
import dev.myatlas.goals.application.GoalTreeView;
import dev.myatlas.goals.application.LockOverrideRequest;
import dev.myatlas.goals.application.NodeCreateRequest;
import dev.myatlas.goals.application.NodeFocusView;
import dev.myatlas.goals.application.NodePatch;
import dev.myatlas.goals.application.NodeService;
import dev.myatlas.goals.application.NodeView;
import dev.myatlas.goals.application.UnlockConditionRequest;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.idempotency.IdempotencyExecutor;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

/** Goal nodes and their dependencies (API-CONTRACT §9.6). */
@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/goals/{goalId}")
@Tag(name = "Goal nodes")
class NodeController {

	private final NodeService nodes;

	private final GoalCommands commands;

	private final CurrentOwner currentOwner;

	NodeController(NodeService nodes, GoalCommands commands, CurrentOwner currentOwner) {
		this.nodes = nodes;
		this.commands = commands;
		this.currentOwner = currentOwner;
	}

	@PostMapping("/nodes")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(operationId = "createGoalNode", summary = "Add a node (top level without parentId)")
	ResponseEntity<NodeView> create(@PathVariable UUID goalId, @Valid @RequestBody NodeCreateRequest request) {
		NodeView node = nodes.create(currentOwner.get(), goalId, request);
		return Locations.created(node.id(), node.version(), node);
	}

	@GetMapping("/tree")
	@Operation(operationId = "getGoalTree", summary = "The whole goal tree, depth first")
	ResponseEntity<GoalTreeView> tree(@PathVariable UUID goalId) {
		GoalTreeView tree = nodes.tree(currentOwner.get(), goalId);
		return Locations.ok(tree.goalVersion(), tree);
	}

	@GetMapping("/nodes/{nodeId}")
	@Operation(operationId = "getGoalNode", summary = "A node")
	ResponseEntity<NodeView> get(@PathVariable UUID goalId, @PathVariable UUID nodeId) {
		NodeView node = nodes.get(currentOwner.get(), goalId, nodeId);
		return Locations.ok(node.version(), node);
	}

	@GetMapping("/nodes/{nodeId}/tree")
	@Operation(operationId = "getGoalNodeFocus", summary = "Focus view: the node, its breadcrumbs and children")
	ResponseEntity<NodeFocusView> focus(@PathVariable UUID goalId, @PathVariable UUID nodeId) {
		NodeFocusView focus = nodes.focus(currentOwner.get(), goalId, nodeId);
		return Locations.ok(focus.node().version(), focus);
	}

	@PatchMapping(path = "/nodes/{nodeId}", consumes = { "application/merge-patch+json", "application/json" })
	@Operation(operationId = "patchGoalNode", summary = "Partial update (merge patch), status change or move")
	ResponseEntity<NodeView> patch(@PathVariable UUID goalId, @PathVariable UUID nodeId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody NodePatch patch) {
		NodeView node = nodes.patch(currentOwner.get(), goalId, nodeId, ifMatch, patch);
		return Locations.ok(node.version(), node);
	}

	@DeleteMapping("/nodes/{nodeId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteGoalNode",
			summary = "Delete a node; with descendants only with cascade=true (else 409 NODE_HAS_CHILDREN)")
	void delete(@PathVariable UUID goalId, @PathVariable UUID nodeId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@RequestParam(defaultValue = "false") boolean cascade) {
		nodes.delete(currentOwner.get(), goalId, nodeId, ifMatch, cascade);
	}

	@PostMapping("/nodes/{nodeId}/complete")
	@Operation(operationId = "completeGoalNode",
			summary = "Complete a node (409 NODE_LOCKED while locked); earns its reward")
	ResponseEntity<NodeView> complete(@PathVariable UUID goalId, @PathVariable UUID nodeId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@RequestHeader(name = IdempotencyExecutor.HEADER, required = false) UUID key) {
		NodeView node = commands.completeNode(currentOwner.get(), goalId, nodeId, ifMatch, key).body();
		return Locations.ok(node.version(), node);
	}

	@PostMapping("/nodes/{nodeId}/reopen")
	@Operation(operationId = "reopenGoalNode",
			summary = "Reopen a completed node; an earned reward returns to PLANNED (FQ-10)")
	ResponseEntity<NodeView> reopen(@PathVariable UUID goalId, @PathVariable UUID nodeId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		NodeView node = nodes.reopen(currentOwner.get(), goalId, nodeId, ifMatch);
		return Locations.ok(node.version(), node);
	}

	@PatchMapping(path = "/nodes/{nodeId}/unlock-condition",
			consumes = { "application/merge-patch+json", "application/json" })
	@Operation(operationId = "setGoalNodeUnlockCondition", summary = "ALL (default) or ANY prerequisites")
	ResponseEntity<NodeView> unlockCondition(@PathVariable UUID goalId, @PathVariable UUID nodeId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody UnlockConditionRequest request) {
		NodeView node = nodes.unlockCondition(currentOwner.get(), goalId, nodeId, ifMatch, request);
		return Locations.ok(node.version(), node);
	}

	@PostMapping("/nodes/{nodeId}/lock-override")
	@Operation(operationId = "overrideGoalNodeLock", summary = "Override the node's lock with a reason (audited)")
	ResponseEntity<NodeView> overrideLock(@PathVariable UUID goalId, @PathVariable UUID nodeId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody LockOverrideRequest request) {
		NodeView node = nodes.overrideLock(currentOwner.get(), goalId, nodeId, ifMatch, request);
		return Locations.ok(node.version(), node);
	}

	@DeleteMapping("/nodes/{nodeId}/lock-override")
	@Operation(operationId = "revokeGoalNodeLockOverride", summary = "Revoke the override of the node's lock")
	ResponseEntity<NodeView> revokeLockOverride(@PathVariable UUID goalId, @PathVariable UUID nodeId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		NodeView node = nodes.revokeLockOverride(currentOwner.get(), goalId, nodeId, ifMatch);
		return Locations.ok(node.version(), node);
	}

	@GetMapping("/dependencies")
	@Operation(operationId = "listGoalDependencies", summary = "The goal's node dependencies (unpaginated)")
	List<DependencyView> dependencies(@PathVariable UUID goalId) {
		return nodes.dependencies(currentOwner.get(), goalId);
	}

	@PostMapping("/dependencies")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(operationId = "addGoalDependency",
			summary = "Make a node wait for another of the same goal (200 if it exists already)")
	ResponseEntity<DependencyView> addDependency(@PathVariable UUID goalId,
			@Valid @RequestBody DependencyRequest request) {
		NodeService.DependencyResult result = nodes.addDependency(currentOwner.get(), goalId, request);
		DependencyView dependency = result.dependency();
		return Locations.createdOrExisting(result.created(), dependency.id(), dependency);
	}

	@DeleteMapping("/dependencies/{dependencyId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "removeGoalDependency", summary = "Remove a dependency")
	void removeDependency(@PathVariable UUID goalId, @PathVariable UUID dependencyId) {
		nodes.removeDependency(currentOwner.get(), goalId, dependencyId);
	}

}
