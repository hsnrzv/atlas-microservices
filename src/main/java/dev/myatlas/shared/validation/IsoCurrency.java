package dev.myatlas.shared.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import dev.myatlas.shared.money.CurrencyCode;

/**
 * The string is a known ISO 4217 alphabetic currency code such as {@code EUR}; {@code null} is valid. The field-error code is {@code IsoCurrency} (API-CONTRACT §4).
 */
@Documented
@Constraint(validatedBy = IsoCurrency.Validator.class)
@Target({ ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT,
		ElementType.TYPE_USE })
@Retention(RetentionPolicy.RUNTIME)
public @interface IsoCurrency {

	String message() default "must be an ISO 4217 currency code";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

	/** Validates {@link IsoCurrency}. */
	class Validator implements jakarta.validation.ConstraintValidator<IsoCurrency, String> {

		@Override
		public boolean isValid(String value, jakarta.validation.ConstraintValidatorContext context) {
		return value == null || CurrencyCode.isValid(value);
		}

	}

}
