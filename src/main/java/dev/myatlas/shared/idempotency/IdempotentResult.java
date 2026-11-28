package dev.myatlas.shared.idempotency;

import java.util.UUID;

/** A response that can be replayed: status, body and the created/affected resource. */
public record IdempotentResult<T>(int status, T body, UUID resourceId, boolean replayed) {

	public static <T> IdempotentResult<T> of(int status, T body, UUID resourceId) {
		return new IdempotentResult<>(status, body, resourceId, false);
	}

}
