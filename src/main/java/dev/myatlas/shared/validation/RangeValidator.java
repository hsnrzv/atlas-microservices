package dev.myatlas.shared.validation;

import java.math.BigDecimal;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** Validates {@link Range}. */
public class RangeValidator implements ConstraintValidator<Range, BigDecimal> {

	private BigDecimal min;

	private BigDecimal max;

	private boolean minInclusive;

	private boolean maxInclusive;

	private int maxScale;

	@Override
	public void initialize(Range annotation) {
		min = new BigDecimal(annotation.min());
		max = new BigDecimal(annotation.max());
		minInclusive = annotation.minInclusive();
		maxInclusive = annotation.maxInclusive();
		maxScale = annotation.maxScale();
	}

	@Override
	public boolean isValid(BigDecimal value, ConstraintValidatorContext context) {
		if (value == null) {
			return true;
		}
		int lower = value.compareTo(min);
		int upper = value.compareTo(max);
		return (minInclusive ? lower >= 0 : lower > 0) && (maxInclusive ? upper <= 0 : upper < 0)
				&& value.stripTrailingZeros().scale() <= maxScale;
	}

}
