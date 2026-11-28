package dev.myatlas.shared.validation;

import java.util.IllformedLocaleException;
import java.util.Locale;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * The string is a well-formed BCP 47 language tag such as {@code de-DE}; {@code null} is valid. The field-error code is {@code LanguageTag} (API-CONTRACT §4).
 */
@Documented
@Constraint(validatedBy = LanguageTag.Validator.class)
@Target({ ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT,
		ElementType.TYPE_USE })
@Retention(RetentionPolicy.RUNTIME)
public @interface LanguageTag {

	String message() default "must be a BCP 47 language tag";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

	/** Validates {@link LanguageTag}. */
	class Validator implements jakarta.validation.ConstraintValidator<LanguageTag, String> {

		@Override
		public boolean isValid(String value, jakarta.validation.ConstraintValidatorContext context) {
		if (value == null) {
			return true;
		}
		if (value.isBlank() || value.length() > 35) {
			return false;
		}
		try {
			Locale locale = new Locale.Builder().setLanguageTag(value).build();
			return !locale.getLanguage().isEmpty();
		}
		catch (IllformedLocaleException ex) {
			return false;
		}
		}

	}

}
