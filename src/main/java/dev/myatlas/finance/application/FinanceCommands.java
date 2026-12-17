package dev.myatlas.finance.application;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.idempotency.IdempotencyExecutor;
import dev.myatlas.shared.idempotency.IdempotencyStore;
import dev.myatlas.shared.idempotency.IdempotentResult;

/**
 * The finance commands that require an {@code Idempotency-Key} (API-CONTRACT §8, §9.8). Runs outside a transaction
 * so the key is claimed in its own.
 */
@Component
public class FinanceCommands {

	static final String CREATE_IMPACT = "POST /finance/goal-impacts";

	static final String REALIZE_IMPACT = "POST /finance/goal-impacts/{impactId}/realize";

	/** The hashed payload of a realisation: the same key on another impact is {@code IDEMPOTENCY_KEY_REUSED}. */
	record RealizePayload(UUID impactId, UUID baselineItemId) {
	}

	private final IdempotencyExecutor executor;

	private final IdempotencyStore store;

	private final ImpactService impacts;

	FinanceCommands(IdempotencyExecutor executor, @Qualifier("financeIdempotencyStore") IdempotencyStore store,
			ImpactService impacts) {
		this.executor = executor;
		this.store = store;
		this.impacts = impacts;
	}

	public IdempotentResult<GoalImpactView> createImpact(OwnerId owner, UUID key, GoalImpactCreateRequest request) {
		requireKey(key);
		return executor.execute(store, owner, CREATE_IMPACT, key, request, GoalImpactView.class, () -> {
			GoalImpactView impact = impacts.create(owner, request);
			return IdempotentResult.of(201, impact, impact.id());
		});
	}

	public IdempotentResult<GoalImpactView> realizeImpact(OwnerId owner, UUID impactId, String ifMatch, UUID key,
			RealizeImpactRequest request) {
		requireKey(key);
		RealizeImpactRequest body = request == null ? RealizeImpactRequest.NONE : request;
		return executor.execute(store, owner, REALIZE_IMPACT, key, new RealizePayload(impactId, body.baselineItemId()),
				GoalImpactView.class,
				() -> IdempotentResult.of(200, impacts.realize(owner, impactId, ifMatch, body), impactId));
	}

	static void requireKey(UUID key) {
		if (key == null) {
			throw AtlasException.validation(IdempotencyExecutor.HEADER, "NotNull",
					"is required for this request (a client-generated UUID)");
		}
	}

}
