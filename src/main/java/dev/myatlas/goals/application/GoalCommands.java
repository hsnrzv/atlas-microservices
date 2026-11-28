package dev.myatlas.goals.application;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.idempotency.IdempotencyExecutor;
import dev.myatlas.shared.idempotency.IdempotencyStore;
import dev.myatlas.shared.idempotency.IdempotentResult;

/**
 * The goal commands that accept an {@code Idempotency-Key} (API-CONTRACT §8): creating a goal and completing a node.
 * Runs outside a transaction so the key is claimed in its own.
 */
@Component
public class GoalCommands {

	static final String CREATE_GOAL = "POST /goals";

	static final String COMPLETE_NODE = "POST /goals/{goalId}/nodes/{nodeId}/complete";

	/** The hashed "payload" of a completion: the same key on another node is {@code IDEMPOTENCY_KEY_REUSED}. */
	record CompleteRequest(UUID goalId, UUID nodeId) {
	}

	private final IdempotencyExecutor executor;

	private final IdempotencyStore store;

	private final GoalService goals;

	private final NodeService nodes;

	GoalCommands(IdempotencyExecutor executor, @Qualifier("goalIdempotencyStore") IdempotencyStore store,
			GoalService goals, NodeService nodes) {
		this.executor = executor;
		this.store = store;
		this.goals = goals;
		this.nodes = nodes;
	}

	public IdempotentResult<GoalView> createGoal(OwnerId owner, UUID key, GoalCreateRequest request) {
		return executor.execute(store, owner, CREATE_GOAL, key, request, GoalView.class, () -> {
			GoalView goal = goals.create(owner, request);
			return IdempotentResult.of(201, goal, goal.id());
		});
	}

	public IdempotentResult<NodeView> completeNode(OwnerId owner, UUID goalId, UUID nodeId, String ifMatch, UUID key) {
		return executor.execute(store, owner, COMPLETE_NODE, key, new CompleteRequest(goalId, nodeId),
				NodeView.class, () -> IdempotentResult.of(200, nodes.complete(owner, goalId, nodeId, ifMatch), nodeId));
	}

}
