package dev.myatlas.finance.infrastructure;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import dev.myatlas.shared.idempotency.JdbcIdempotencyStore;

/** The finance module's {@code Idempotency-Key}s on {@code finance_idempotency_key} (PLAN-DATABASE §6.3). */
@Component("financeIdempotencyStore")
class FinanceIdempotencyStore extends JdbcIdempotencyStore {

	FinanceIdempotencyStore(JdbcClient jdbc) {
		super(jdbc, "finance_idempotency_key");
	}

}
