package dev.myatlas.goals.infrastructure;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.idempotency.IdempotencyStore;

/** {@link IdempotencyStore} of the goals module on {@code goal_idempotency_key} (PLAN-DATABASE §6.2). */
@Component("goalIdempotencyStore")
class JdbcIdempotencyStore implements IdempotencyStore {

	private final JdbcClient jdbc;

	JdbcIdempotencyStore(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public Optional<StoredKey> find(OwnerId owner, String endpoint, UUID key) {
		return jdbc.sql("""
				SELECT request_hash, state, response_status, response_body::text AS response_body, expires_at
				FROM goal_idempotency_key
				WHERE owner_id = :owner AND endpoint = :endpoint AND idempotency_key = :key
				""")
			.param("owner", owner.value())
			.param("endpoint", endpoint)
			.param("key", key)
			.query((rs, row) -> new StoredKey(rs.getString("request_hash"), "COMPLETED".equals(rs.getString("state")),
					rs.getInt("response_status"), rs.getString("response_body"),
					rs.getTimestamp("expires_at").toInstant()))
			.optional();
	}

	@Override
	public boolean tryStart(OwnerId owner, String endpoint, UUID key, String requestHash, Instant now,
			Instant expiresAt) {
		return jdbc.sql("""
				INSERT INTO goal_idempotency_key
				    (owner_id, endpoint, idempotency_key, request_hash, state, created_at, expires_at)
				VALUES (:owner, :endpoint, :key, :hash, 'IN_PROGRESS', :now, :expiresAt)
				ON CONFLICT DO NOTHING
				""")
			.param("owner", owner.value())
			.param("endpoint", endpoint)
			.param("key", key)
			.param("hash", requestHash)
			.param("now", Timestamp.from(now))
			.param("expiresAt", Timestamp.from(expiresAt))
			.update() == 1;
	}

	@Override
	public void complete(OwnerId owner, String endpoint, UUID key, int status, String responseBody, UUID resourceId) {
		jdbc.sql("""
				UPDATE goal_idempotency_key
				SET state = 'COMPLETED', response_status = :status, response_body = CAST(:body AS JSONB),
				    resource_id = :resourceId
				WHERE owner_id = :owner AND endpoint = :endpoint AND idempotency_key = :key
				""")
			.param("status", status)
			.param("body", responseBody)
			.param("resourceId", resourceId)
			.param("owner", owner.value())
			.param("endpoint", endpoint)
			.param("key", key)
			.update();
	}

	@Override
	public void delete(OwnerId owner, String endpoint, UUID key) {
		jdbc.sql("""
				DELETE FROM goal_idempotency_key
				WHERE owner_id = :owner AND endpoint = :endpoint AND idempotency_key = :key
				""")
			.param("owner", owner.value())
			.param("endpoint", endpoint)
			.param("key", key)
			.update();
	}

}
