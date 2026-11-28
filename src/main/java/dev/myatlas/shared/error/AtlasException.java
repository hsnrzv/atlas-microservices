package dev.myatlas.shared.error;

import java.util.List;
import java.util.Objects;

/**
 * A business or protocol error with a catalogue {@link ErrorCode}; rendered as Problem Details by
 * {@link ProblemDetailsAdvice}. The detail is English and must not contain personal values.
 */
public class AtlasException extends RuntimeException {

	private final ErrorCode code;

	private final transient List<FieldViolation> errors;

	private final String etag;

	public AtlasException(ErrorCode code, String detail, List<FieldViolation> errors, String etag) {
		super(detail);
		this.code = Objects.requireNonNull(code, "code");
		this.errors = errors == null ? List.of() : List.copyOf(errors);
		this.etag = etag;
	}

	public static AtlasException of(ErrorCode code, String detail) {
		return new AtlasException(code, detail, List.of(), null);
	}

	public static AtlasException notFound(String what) {
		return of(ErrorCode.RESOURCE_NOT_FOUND, what + " not found.");
	}

	public static AtlasException validation(List<FieldViolation> errors) {
		return new AtlasException(ErrorCode.VALIDATION_FAILED, validationDetail(errors.size()), errors, null);
	}

	public static AtlasException validation(String field, String code, String message) {
		return validation(List.of(FieldViolation.of(field, code, message)));
	}

	public static AtlasException rule(String detail) {
		return of(ErrorCode.BUSINESS_RULE_VIOLATED, detail);
	}

	static String validationDetail(int count) {
		return count == 1 ? "1 field is invalid." : count + " fields are invalid.";
	}

	public ErrorCode code() {
		return code;
	}

	public List<FieldViolation> errors() {
		return errors;
	}

	/** The current {@code ETag} to return with the error (e.g. on {@code 412}), or {@code null}. */
	public String etag() {
		return etag;
	}

}
