package dev.myatlas.goals.infrastructure;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import dev.myatlas.shared.idempotency.JdbcIdempotencyStore;

/** The goals module's {@code Idempotency-Key}s on {@code goal_idempotency_key} (PLAN-DATABASE §6.2). */
@Component("goalIdempotencyStore")
class GoalIdempotencyStore extends JdbcIdempotencyStore {

	GoalIdempotencyStore(JdbcClient jdbc) {
		super(jdbc, "goal_idempotency_key");
	}

}
