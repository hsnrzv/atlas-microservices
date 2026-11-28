package dev.myatlas.shared.error;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/**
 * One entry of {@code errors[]}: the JSON path of the field, the constraint name (or {@code InvalidEnum},
 * {@code InvalidFormat}, {@code Unknown}) and an English message. Never contains the rejected value.
 */
@Schema(name = "FieldError")
public record FieldViolation(
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "title") String field,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "NotBlank") String code,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "must not be blank") String message) {

	public static FieldViolation of(String field, String code, String message) {
		return new FieldViolation(field, code, message);
	}

	public FieldViolation prefixed(String prefix) {
		return new FieldViolation(field == null || field.isEmpty() ? prefix : prefix + "." + field, code, message);
	}

}
