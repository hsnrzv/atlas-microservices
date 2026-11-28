package dev.myatlas.shared.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * A decimal within bounds and with at most {@code maxScale} decimals; {@code null} is valid. The field-error
 * code is {@code Range} (API-CONTRACT §4).
 */
@Documented
@Constraint(validatedBy = RangeValidator.class)
@Target({ ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT,
		ElementType.TYPE_USE })
@Retention(RetentionPolicy.RUNTIME)
public @interface Range {

	String message() default "must be within the allowed range";

	String min();

	boolean minInclusive() default true;

	String max();

	boolean maxInclusive() default true;

	int maxScale() default 4;

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

}
