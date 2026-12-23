package dev.myatlas.property.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.List;

import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.money.Money;

/** Checks and renders the decimals of a candidate: amounts in its currency, area, percentages. */
final class Decimals {

	/** Largest number of integer digits of a {@code NUMERIC(19,4)} column. */
	private static final int MAX_INTEGER_DIGITS = 15;

	private Decimals() {
	}

	/**
	 * Adds a violation if an entered amount has more decimals than the currency's minor unit (EUR 2, JPY 0, never
	 * more than 4) or does not fit {@code NUMERIC(19,4)}; the sign is checked by Bean Validation.
	 */
	static void checkAmount(String field, BigDecimal amount, String currency, List<FieldViolation> errors) {
		if (amount == null || currency == null) {
			return;
		}
		int maxScale = maxScale(currency);
		BigDecimal stripped = amount.stripTrailingZeros();
		if (Math.max(stripped.scale(), 0) > maxScale) {
			errors.add(FieldViolation.of(field, "Scale", "must have at most " + maxScale + " decimals for " + currency));
		}
		else if (stripped.precision() - stripped.scale() > MAX_INTEGER_DIGITS) {
			errors.add(FieldViolation.of(field, "Range", "is too large"));
		}
	}

	/** An entered amount with the currency's scale, so it reads the same before and after it is stored. */
	static BigDecimal amount(BigDecimal amount, String currency) {
		return amount == null ? null : amount.setScale(maxScale(currency), RoundingMode.UNNECESSARY);
	}

	/** A value with the column's scale; the value was validated to have at most that many decimals. */
	static BigDecimal scaled(BigDecimal value, int scale) {
		return value == null ? null : value.setScale(scale, RoundingMode.UNNECESSARY);
	}

	/** A stored amount ({@code NUMERIC(19,4)}) with the currency's minor-unit decimals, e.g. {@code 1250.00}. */
	static BigDecimal display(BigDecimal amount, String currency) {
		if (amount == null) {
			return null;
		}
		int digits = maxScale(currency);
		BigDecimal stripped = amount.stripTrailingZeros();
		return stripped.scale() <= digits ? stripped.setScale(digits) : stripped;
	}

	private static int maxScale(String currency) {
		int digits = Currency.getInstance(currency).getDefaultFractionDigits();
		return digits < 0 ? Money.MAX_SCALE : Math.min(digits, Money.MAX_SCALE);
	}

}
