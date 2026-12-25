package dev.myatlas.shared.error;

import java.net.URI;
import java.util.Locale;

import org.springframework.http.HttpStatus;

/**
 * The stable error catalogue of API-CONTRACT §4. Codes are never renamed or removed; new ones may be added.
 * Each code maps to one status and to the Problem {@code type} {@code urn:problem:atlas:<kebab-case-code>}.
 */
public enum ErrorCode {

	MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, "Malformed request"),
	VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Request validation failed"),
	UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "Authentication required"),
	FORBIDDEN(HttpStatus.FORBIDDEN, "Access denied"),
	CSRF_REJECTED(HttpStatus.FORBIDDEN, "CSRF token rejected"),
	RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "Resource not found"),
	METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "Method not allowed"),
	NOT_ACCEPTABLE(HttpStatus.NOT_ACCEPTABLE, "Not acceptable"),
	NODE_LOCKED(HttpStatus.CONFLICT, "Node is locked"),
	NODE_HAS_CHILDREN(HttpStatus.CONFLICT, "Node has children"),
	DEPENDENCY_CYCLE(HttpStatus.CONFLICT, "Dependency cycle"),
	CROSS_GOAL_DEPENDENCY(HttpStatus.CONFLICT, "Cross-goal dependency"),
	INVALID_STATUS_TRANSITION(HttpStatus.CONFLICT, "Invalid status transition"),
	REWARD_NOT_EARNED(HttpStatus.CONFLICT, "Reward not earned"),
	IDEMPOTENCY_IN_PROGRESS(HttpStatus.CONFLICT, "Request still in progress"),
	VERSION_CONFLICT(HttpStatus.PRECONDITION_FAILED, "Version conflict"),
	UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported media type"),
	IDEMPOTENCY_KEY_REUSED(HttpStatus.UNPROCESSABLE_CONTENT, "Idempotency key reused"),
	CURRENCY_MISMATCH(HttpStatus.UNPROCESSABLE_CONTENT, "Currency mismatch"),
	GOAL_TOO_LARGE(HttpStatus.UNPROCESSABLE_CONTENT, "Goal too large"),
	BUSINESS_RULE_VIOLATED(HttpStatus.UNPROCESSABLE_CONTENT, "Business rule violated"),
	PRECONDITION_REQUIRED(HttpStatus.PRECONDITION_REQUIRED, "Precondition required"),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Internal error");

	private static final String TYPE_PREFIX = "urn:problem:atlas:";

	private final HttpStatus status;

	private final String title;

	ErrorCode(HttpStatus status, String title) {
		this.status = status;
		this.title = title;
	}

	public HttpStatus status() {
		return status;
	}

	public String title() {
		return title;
	}

	public URI type() {
		return URI.create(TYPE_PREFIX + name().toLowerCase(Locale.ROOT).replace('_', '-'));
	}

	/** The catalogue code for a status the framework produced itself (404, 405, ...). */
	public static ErrorCode forStatus(int status) {
		return switch (status) {
			case 400 -> MALFORMED_REQUEST;
			case 401 -> UNAUTHENTICATED;
			case 403 -> FORBIDDEN;
			case 404 -> RESOURCE_NOT_FOUND;
			case 405 -> METHOD_NOT_ALLOWED;
			case 406 -> NOT_ACCEPTABLE;
			case 409 -> BUSINESS_RULE_VIOLATED;
			case 412 -> VERSION_CONFLICT;
			case 415 -> UNSUPPORTED_MEDIA_TYPE;
			case 422 -> BUSINESS_RULE_VIOLATED;
			case 428 -> PRECONDITION_REQUIRED;
			default -> status >= 500 ? INTERNAL_ERROR : MALFORMED_REQUEST;
		};
	}

}
