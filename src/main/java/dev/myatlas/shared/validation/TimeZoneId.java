package dev.myatlas.shared.validation;

import java.time.ZoneId;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * The string is an IANA time zone ID such as {@code Europe/Berlin}; {@code null} is valid. The field-error code is {@code TimeZoneId} (API-CONTRACT §4).
 */
@Documented
@Constraint(validatedBy = TimeZoneId.Validator.class)
@Target({ ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT,
		ElementType.TYPE_USE })
@Retention(RetentionPolicy.RUNTIME)
public @interface TimeZoneId {

	String message() default "must be an IANA time zone ID";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

	/** Validates {@link TimeZoneId}. */
	class Validator implements jakarta.validation.ConstraintValidator<TimeZoneId, String> {

		@Override
		public boolean isValid(String value, jakarta.validation.ConstraintValidatorContext context) {
		if (value == null) {
			return true;
		}
		try {
			return ZoneId.getAvailableZoneIds().contains(value) || "UTC".equals(value);
		}
		catch (RuntimeException ex) {
			return false;
		}
		}

	}

}
