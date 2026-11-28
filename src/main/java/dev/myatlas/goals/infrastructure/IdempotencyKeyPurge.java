package dev.myatlas.goals.infrastructure;

import java.sql.Timestamp;
import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Deletes expired {@code goal_idempotency_key} rows (24 h lifetime, API-CONTRACT §8, PLAN-DATABASE §11). The delete
 * is idempotent, so concurrent runs on several replicas are harmless. Expired keys that are still present are already
 * ignored by {@code IdempotencyExecutor}; the purge only bounds the table size.
 */
@Component
class IdempotencyKeyPurge {

	private static final Logger log = LoggerFactory.getLogger(IdempotencyKeyPurge.class);

	private final JdbcClient jdbc;

	private final Clock clock;

	IdempotencyKeyPurge(JdbcClient jdbc, Clock clock) {
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Scheduled(cron = "${atlas.idempotency.purge-cron:0 17 * * * *}")
	int purgeExpired() {
		int deleted = jdbc.sql("DELETE FROM goal_idempotency_key WHERE expires_at <= :now")
			.param("now", Timestamp.from(clock.instant()))
			.update();
		if (deleted > 0) {
			log.info("Purged {} expired idempotency keys", deleted);
		}
		return deleted;
	}

}
