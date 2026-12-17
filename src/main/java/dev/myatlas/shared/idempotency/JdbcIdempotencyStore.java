package dev.myatlas.shared.idempotency;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.jdbc.core.simple.JdbcClient;

import dev.myatlas.shared.OwnerId;

/**
 * {@link IdempotencyStore} on a module's {@code <module>_idempotency_key} table (PLAN-DATABASE §6.2). Each module that
 * accepts keys registers a subclass as a bean; {@link IdempotencyKeyPurge} purges all of them.
 */
public class JdbcIdempotencyStore implements IdempotencyStore {

	private static final Pattern TABLE = Pattern.compile("^[a-z]+_idempotency_key$");

	private final JdbcClient jdbc;

	private final String table;

	protected JdbcIdempotencyStore(JdbcClient jdbc, String table) {
		if (!TABLE.matcher(table).matches()) {
			throw new IllegalArgumentException("Not an idempotency key table: " + table);
		}
		this.jdbc = jdbc;
		this.table = table;
	}

	/** The table name, e.g. {@code goal_idempotency_key}. */
	public String table() {
		return table;
	}

	/** Deletes the entries that expired at {@code now}; returns their number. */
	int purgeExpired(Instant now) {
		return jdbc.sql("DELETE FROM " + table + " WHERE expires_at <= :now")
			.param("now", Timestamp.from(now))
			.update();
	}

	@Override
	public Optional<StoredKey> find(OwnerId owner, String endpoint, UUID key) {
		return jdbc.sql("""
				SELECT request_hash, state, response_status, response_body::text AS response_body, expires_at
				FROM %s
				WHERE owner_id = :owner AND endpoint = :endpoint AND idempotency_key = :key
				""".formatted(table))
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
				INSERT INTO %s
				    (owner_id, endpoint, idempotency_key, request_hash, state, created_at, expires_at)
				VALUES (:owner, :endpoint, :key, :hash, 'IN_PROGRESS', :now, :expiresAt)
				ON CONFLICT DO NOTHING
				""".formatted(table))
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
				UPDATE %s
				SET state = 'COMPLETED', response_status = :status, response_body = CAST(:body AS JSONB),
				    resource_id = :resourceId
				WHERE owner_id = :owner AND endpoint = :endpoint AND idempotency_key = :key
				""".formatted(table))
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
				DELETE FROM %s
				WHERE owner_id = :owner AND endpoint = :endpoint AND idempotency_key = :key
				""".formatted(table))
			.param("owner", owner.value())
			.param("endpoint", endpoint)
			.param("key", key)
			.update();
	}

}
