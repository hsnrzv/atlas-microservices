package dev.myatlas.goals.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import dev.myatlas.ApiIntegrationTest;

class IdempotencyKeyPurgeIT extends ApiIntegrationTest {

	@Autowired
	IdempotencyKeyPurge purge;

	@Test
	void deletesOnlyExpiredKeys() {
		get("/api/v1/profile").exchange().expectStatus().isOk();
		UUID owner = ownerId();
		Instant now = Instant.now();
		UUID expired = insertKey(owner, now.minus(Duration.ofHours(25)), now.minus(Duration.ofHours(1)));
		UUID valid = insertKey(owner, now.minus(Duration.ofHours(1)), now.plus(Duration.ofHours(23)));

		assertThat(purge.purgeExpired()).isGreaterThanOrEqualTo(1);
		assertThat(purge.purgeExpired()).isZero();

		assertThat(keys(owner, expired)).isZero();
		assertThat(keys(owner, valid)).isOne();
	}

	private UUID insertKey(UUID owner, Instant createdAt, Instant expiresAt) {
		UUID key = UUID.randomUUID();
		jdbc.update("""
				insert into atlas.goal_idempotency_key
				    (owner_id, endpoint, idempotency_key, request_hash, state, created_at, expires_at)
				values (?, 'POST /goals', ?, ?, 'IN_PROGRESS', ?, ?)""", owner, key, "a".repeat(64),
				Timestamp.from(createdAt), Timestamp.from(expiresAt));
		return key;
	}

	private int keys(UUID owner, UUID key) {
		return jdbc.queryForObject(
				"select count(*) from atlas.goal_idempotency_key where owner_id = ? and idempotency_key = ?",
				Integer.class, owner, key);
	}

}
