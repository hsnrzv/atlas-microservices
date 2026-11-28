package dev.myatlas.shared.idempotency;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import dev.myatlas.shared.OwnerId;

/**
 * Per-module storage of {@code Idempotency-Key}s (API-CONTRACT §8). Each module that accepts keys implements it on
 * its own table ({@code goal_idempotency_key}, later {@code finance_idempotency_key}).
 */
public interface IdempotencyStore {

	/** The stored entry, or empty. */
	Optional<StoredKey> find(OwnerId owner, String endpoint, UUID key);

	/** Inserts an {@code IN_PROGRESS} entry; {@code false} if one exists already. */
	boolean tryStart(OwnerId owner, String endpoint, UUID key, String requestHash, Instant now, Instant expiresAt);

	/** Stores the response of a finished request (runs inside the request's transaction). */
	void complete(OwnerId owner, String endpoint, UUID key, int status, String responseBody, UUID resourceId);

	/** Removes an entry (failed request or expired entry). */
	void delete(OwnerId owner, String endpoint, UUID key);

	record StoredKey(String requestHash, boolean completed, int responseStatus, String responseBody,
			Instant expiresAt) {
	}

}
