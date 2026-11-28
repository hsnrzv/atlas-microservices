package dev.myatlas.shared.idempotency;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import java.util.function.Supplier;

import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.ErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs a request at most once per {@code Idempotency-Key} (API-CONTRACT §8): the same key and payload replays the
 * stored status and body, a different payload is {@code 422 IDEMPOTENCY_KEY_REUSED}, a request still running is
 * {@code 409 IDEMPOTENCY_IN_PROGRESS}. Keys live 24 hours. Without a key the action simply runs.
 */
@Component
public class IdempotencyExecutor {

	public static final String HEADER = "Idempotency-Key";

	static final Duration LIFETIME = Duration.ofHours(24);

	private final JsonMapper jsonMapper;

	private final Clock clock;

	private final TransactionTemplate newTransaction;

	private final TransactionTemplate transaction;

	public IdempotencyExecutor(JsonMapper jsonMapper, Clock clock, PlatformTransactionManager transactionManager) {
		this.jsonMapper = jsonMapper;
		this.clock = clock;
		this.newTransaction = new TransactionTemplate(transactionManager);
		this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		this.transaction = new TransactionTemplate(transactionManager);
	}

	public <T> IdempotentResult<T> execute(IdempotencyStore store, OwnerId owner, String endpoint, UUID key,
			Object request, Class<T> responseType, Supplier<IdempotentResult<T>> action) {
		if (key == null) {
			return transaction.execute(status -> action.get());
		}
		String hash = hash(request);
		Instant now = clock.instant();
		IdempotentResult<T> replay = newTransaction.execute(status -> start(store, owner, endpoint, key, hash, now,
				responseType));
		if (replay != null) {
			return replay;
		}
		try {
			return transaction.execute(status -> {
				IdempotentResult<T> result = action.get();
				store.complete(owner, endpoint, key, result.status(), jsonMapper.writeValueAsString(result.body()),
						result.resourceId());
				return result;
			});
		}
		catch (RuntimeException | Error ex) {
			newTransaction.executeWithoutResult(status -> store.delete(owner, endpoint, key));
			throw ex;
		}
	}

	private <T> IdempotentResult<T> start(IdempotencyStore store, OwnerId owner, String endpoint, UUID key,
			String hash, Instant now, Class<T> responseType) {
		if (store.tryStart(owner, endpoint, key, hash, now, now.plus(LIFETIME))) {
			return null;
		}
		IdempotencyStore.StoredKey stored = store.find(owner, endpoint, key).orElse(null);
		if (stored == null || !stored.expiresAt().isAfter(now)) {
			if (stored != null) {
				store.delete(owner, endpoint, key);
			}
			if (store.tryStart(owner, endpoint, key, hash, now, now.plus(LIFETIME))) {
				return null;
			}
			throw inProgress();
		}
		if (!stored.requestHash().equals(hash)) {
			throw AtlasException.of(ErrorCode.IDEMPOTENCY_KEY_REUSED,
					"This Idempotency-Key was already used with a different request.");
		}
		if (!stored.completed()) {
			throw inProgress();
		}
		T body = stored.responseBody() == null ? null : jsonMapper.readValue(stored.responseBody(), responseType);
		return new IdempotentResult<>(stored.responseStatus(), body, null, true);
	}

	private static AtlasException inProgress() {
		return AtlasException.of(ErrorCode.IDEMPOTENCY_IN_PROGRESS,
				"A request with this Idempotency-Key is still being processed.");
	}

	String hash(Object request) {
		try {
			byte[] json = request == null ? "null".getBytes(StandardCharsets.UTF_8)
					: jsonMapper.writeValueAsBytes(request);
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json));
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
