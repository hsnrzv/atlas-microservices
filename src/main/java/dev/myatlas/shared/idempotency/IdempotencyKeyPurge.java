package dev.myatlas.shared.idempotency;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Deletes expired rows from every module's idempotency key table (24 h lifetime, API-CONTRACT §8, PLAN-DATABASE §11).
 * The delete is idempotent, so concurrent runs on several replicas are harmless. Expired keys that are still present
 * are already ignored by {@link IdempotencyExecutor}; the purge only bounds the table size.
 */
@Component
class IdempotencyKeyPurge {

	private static final Logger log = LoggerFactory.getLogger(IdempotencyKeyPurge.class);

	private final List<JdbcIdempotencyStore> stores;

	private final Clock clock;

	IdempotencyKeyPurge(List<JdbcIdempotencyStore> stores, Clock clock) {
		this.stores = stores;
		this.clock = clock;
	}

	@Scheduled(cron = "${atlas.idempotency.purge-cron:0 17 * * * *}")
	int purgeExpired() {
		Instant now = clock.instant();
		int total = 0;
		for (JdbcIdempotencyStore store : stores) {
			int deleted = store.purgeExpired(now);
			if (deleted > 0) {
				log.info("Purged {} expired idempotency keys from {}", deleted, store.table());
			}
			total += deleted;
		}
		return total;
	}

}
