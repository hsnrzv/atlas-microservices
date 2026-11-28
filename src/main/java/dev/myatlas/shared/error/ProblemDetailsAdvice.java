package dev.myatlas.shared.error;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.exc.PropertyBindingException;

/**
 * Renders every error as RFC 9457 Problem Details with the members {@code type}, {@code code} and, for field
 * errors, {@code errors[]} (API-CONTRACT §4). Framework errors keep their status and get the matching catalogue
 * code; unexpected errors become {@code 500 INTERNAL_ERROR} with a {@code traceId} that is also logged.
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class ProblemDetailsAdvice extends ResponseEntityExceptionHandler {

	private static final Logger LOG = LoggerFactory.getLogger(ProblemDetailsAdvice.class);

	/** Builds the problem body for a catalogue code; also used by the security entry points. */
	public static ProblemDetail problem(ErrorCode code, String detail, List<FieldViolation> errors) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.status(), detail);
		problem.setType(code.type());
		problem.setTitle(code.title());
		problem.setProperty("code", code.name());
		if (errors != null && !errors.isEmpty()) {
			problem.setProperty("errors", errors);
		}
		return problem;
	}

	@ExceptionHandler(AtlasException.class)
	ResponseEntity<Object> handleAtlas(AtlasException ex, HttpServletRequest request) {
		HttpHeaders headers = new HttpHeaders();
		if (ex.etag() != null) {
			headers.setETag(ex.etag());
		}
		return ResponseEntity.status(ex.code().status())
			.headers(headers)
			.body(withInstance(problem(ex.code(), ex.getMessage(), ex.errors()), request));
	}

	@ExceptionHandler(OptimisticLockingFailureException.class)
	ResponseEntity<Object> handleOptimisticLock(OptimisticLockingFailureException ex, HttpServletRequest request) {
		return ResponseEntity.status(HttpStatus.PRECONDITION_FAILED)
			.body(withInstance(problem(ErrorCode.VERSION_CONFLICT,
					"The resource was changed concurrently; reload and retry.", List.of()), request));
	}

	@ExceptionHandler(ConstraintViolationException.class)
	ResponseEntity<Object> handleConstraintViolation(ConstraintViolationException ex, HttpServletRequest request) {
		List<FieldViolation> errors = ex.getConstraintViolations()
			.stream()
			.map(v -> FieldViolation.of(v.getPropertyPath().toString(),
					v.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName(), v.getMessage()))
			.toList();
		return ResponseEntity.badRequest()
			.body(withInstance(problem(ErrorCode.VALIDATION_FAILED, AtlasException.validationDetail(errors.size()),
					errors), request));
	}

	@ExceptionHandler(AuthenticationException.class)
	ResponseEntity<Object> handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
			.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
			.body(withInstance(problem(ErrorCode.UNAUTHENTICATED, "Authentication is required.", List.of()),
					request));
	}

	@ExceptionHandler(AccessDeniedException.class)
	ResponseEntity<Object> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
		return ResponseEntity.status(HttpStatus.FORBIDDEN)
			.body(withInstance(problem(ErrorCode.FORBIDDEN, "Access to this resource is denied.", List.of()),
					request));
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<Object> handleUnexpected(Exception ex, HttpServletRequest request) {
		String traceId = UUID.randomUUID().toString();
		LOG.error("Unexpected error [traceId={}]", traceId, ex);
		ProblemDetail problem = problem(ErrorCode.INTERNAL_ERROR, "An unexpected error occurred.", List.of());
		problem.setProperty("traceId", traceId);
		return ResponseEntity.internalServerError().body(withInstance(problem, request));
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		List<FieldViolation> errors = new ArrayList<>();
		for (FieldError error : ex.getBindingResult().getFieldErrors()) {
			errors.add(FieldViolation.of(error.getField(), constraintName(error.getCode()),
					error.getDefaultMessage()));
		}
		ex.getBindingResult()
			.getGlobalErrors()
			.forEach(error -> errors.add(FieldViolation.of("", constraintName(error.getCode()),
					error.getDefaultMessage())));
		return validationFailed(ex, errors, headers, request);
	}

	@Override
	protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		List<FieldViolation> errors = new ArrayList<>();
		ex.getParameterValidationResults().forEach(result -> {
			String name = result.getMethodParameter().getParameterName();
			for (var error : result.getResolvableErrors()) {
				String field = error instanceof FieldError fieldError ? fieldError.getField() : name;
				errors.add(FieldViolation.of(field, constraintName(firstCode(error)), error.getDefaultMessage()));
			}
		});
		return validationFailed(ex, errors, headers, request);
	}

	@Override
	protected ResponseEntity<Object> handleMissingServletRequestParameter(MissingServletRequestParameterException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return validationFailed(ex, List.of(FieldViolation.of(ex.getParameterName(), "NotNull", "must not be null")),
				headers, request);
	}

	@Override
	protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		String field = ex instanceof MethodArgumentTypeMismatchException mismatch ? mismatch.getName()
				: ex.getPropertyName();
		Class<?> type = ex.getRequiredType();
		FieldViolation violation = (type != null && type.isEnum())
				? FieldViolation.of(field, "InvalidEnum", enumMessage(type))
				: FieldViolation.of(field, "InvalidFormat", "has an invalid format");
		return validationFailed(ex, List.of(violation), headers, request);
	}

	@Override
	protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		ErrorCode code = ErrorCode.MALFORMED_REQUEST;
		String detail = "The request body could not be read.";
		List<FieldViolation> errors = List.of();
		JacksonException jackson = jacksonCause(ex);
		if (jackson != null && !jackson.getPath().isEmpty()) {
			String field = path(jackson.getPath());
			if (jackson instanceof PropertyBindingException) {
				errors = List.of(FieldViolation.of(field, "Unknown", "is not a known property"));
				detail = "The request body contains an unknown property.";
			}
			else if (jackson instanceof InvalidFormatException invalid) {
				Class<?> target = invalid.getTargetType();
				code = ErrorCode.VALIDATION_FAILED;
				detail = AtlasException.validationDetail(1);
				errors = List.of((target != null && target.isEnum())
						? FieldViolation.of(field, "InvalidEnum", enumMessage(target))
						: FieldViolation.of(field, "InvalidFormat", "has an invalid format"));
			}
			else if (jackson instanceof MismatchedInputException) {
				errors = List.of(FieldViolation.of(field, "InvalidFormat", "has the wrong JSON type"));
				detail = "The request body contains a value of the wrong type.";
			}
		}
		return handleExceptionInternal(ex, problem(code, detail, errors), headers, code.status(), request);
	}

	/** Adds {@code type} and {@code code} to problems the framework built itself (404, 405, 415, ...). */
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception ex, @Nullable Object body, HttpHeaders headers,
			HttpStatusCode statusCode, WebRequest request) {
		if (body == null && ex instanceof ErrorResponse errorResponse) {
			body = errorResponse.updateAndGetBody(getMessageSource(), LocaleContextHolder.getLocale());
		}
		if (body instanceof ProblemDetail problem && (problem.getProperties() == null
				|| !problem.getProperties().containsKey("code"))) {
			ErrorCode code = ErrorCode.forStatus(statusCode.value());
			problem.setType(code.type());
			problem.setProperty("code", code.name());
			if (statusCode.is5xxServerError()) {
				String traceId = UUID.randomUUID().toString();
				LOG.error("Request failed [traceId={}]", traceId, ex);
				problem.setProperty("traceId", traceId);
			}
		}
		return super.handleExceptionInternal(ex, body, headers, statusCode, request);
	}

	private static ProblemDetail withInstance(ProblemDetail problem, HttpServletRequest request) {
		problem.setInstance(URI.create(request.getRequestURI()));
		return problem;
	}

	private ResponseEntity<Object> validationFailed(Exception ex, List<FieldViolation> errors, HttpHeaders headers,
			WebRequest request) {
		ProblemDetail body = problem(ErrorCode.VALIDATION_FAILED, AtlasException.validationDetail(errors.size()),
				errors);
		return handleExceptionInternal(ex, body, headers, HttpStatus.BAD_REQUEST, request);
	}

	private static @Nullable JacksonException jacksonCause(Throwable ex) {
		for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
			if (cause instanceof JacksonException jackson) {
				return jackson;
			}
		}
		return null;
	}

	static String path(List<JacksonException.Reference> references) {
		StringBuilder path = new StringBuilder();
		for (JacksonException.Reference reference : references) {
			if (reference.getPropertyName() != null) {
				if (!path.isEmpty()) {
					path.append('.');
				}
				path.append(reference.getPropertyName());
			}
			else if (reference.getIndex() >= 0) {
				path.append('[').append(reference.getIndex()).append(']');
			}
		}
		return path.toString();
	}

	private static String enumMessage(Class<?> type) {
		return "must be one of " + Arrays.stream(type.getEnumConstants())
			.map(Object::toString)
			.collect(Collectors.joining(", "));
	}

	private static @Nullable String firstCode(MessageSourceResolvable error) {
		String[] codes = error.getCodes();
		return (codes == null || codes.length == 0) ? null : codes[codes.length - 1];
	}

	/** Spring message codes end with the constraint's simple name ({@code NotBlank.goal.title} → {@code NotBlank}). */
	private static String constraintName(@Nullable String code) {
		if (code == null) {
			return "Invalid";
		}
		int dot = code.indexOf('.');
		return dot < 0 ? code : code.substring(0, dot);
	}

}
