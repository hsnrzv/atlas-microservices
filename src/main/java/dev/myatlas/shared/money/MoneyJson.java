package dev.myatlas.shared.money;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;

import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.validation.IsoCurrency;

/**
 * {@link Money} on the wire (API-CONTRACT §5): {@code { "amount": "1250.00", "currency": "EUR" }}. Amounts the owner
 * enters are never negative (see {@link #inputViolations}); calculated results can be.
 */
@Schema(name = "Money", description = "An amount in one ISO 4217 currency. Entered amounts are never negative; "
		+ "the direction comes from the category. Calculated results (e.g. net cash flow) can be negative.")
public record MoneyJson(@Schema(requiredMode = RequiredMode.REQUIRED, example = "1250.00") @NotNull BigDecimal amount,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "EUR", pattern = "^[A-Z]{3}$") @NotNull @IsoCurrency String currency) {

	/** Largest number of integer digits of a {@code NUMERIC(19,4)} column. */
	private static final int MAX_INTEGER_DIGITS = 15;

	/** Rendered with the currency's minor-unit decimals ({@code "1250.00"}, not the stored {@code 1250.0000}). */
	public static MoneyJson of(Money money) {
		if (money == null) {
			return null;
		}
		String currency = money.currency().value();
		return new MoneyJson(display(money.amount(), currency), currency);
	}

	public static MoneyJson of(BigDecimal amount, String currency) {
		return new MoneyJson(amount, currency);
	}

	/** The amount without insignificant trailing zeros beyond {@link Money#MAX_SCALE}. */
	public Money toMoney() {
		BigDecimal value = amount;
		if (value.scale() > Money.MAX_SCALE) {
			value = value.stripTrailingZeros();
			value = value.scale() < 0 ? value.setScale(0) : value;
		}
		return new Money(value, CurrencyCode.of(currency));
	}

	private static BigDecimal display(BigDecimal amount, String currency) {
		int digits = Math.max(Currency.getInstance(currency).getDefaultFractionDigits(), 0);
		BigDecimal stripped = amount.stripTrailingZeros();
		if (stripped.scale() <= digits) {
			return stripped.setScale(digits);
		}
		return stripped;
	}

	/**
	 * Checks an entered amount beyond Bean Validation: not negative, at most the currency's minor-unit decimals
	 * (EUR 2, JPY 0; never more than 4) and within {@code NUMERIC(19,4)}. Fields are reported under {@code path}.
	 */
	public List<FieldViolation> inputViolations(String path) {
		List<FieldViolation> errors = new ArrayList<>();
		if (amount == null || currency == null || !CurrencyCode.isValid(currency)) {
			return errors;
		}
		if (amount.signum() < 0) {
			errors.add(FieldViolation.of(path + ".amount", "Min", "must not be negative"));
		}
		int digits = Currency.getInstance(currency).getDefaultFractionDigits();
		int maxScale = digits < 0 ? Money.MAX_SCALE : Math.min(digits, Money.MAX_SCALE);
		BigDecimal stripped = amount.stripTrailingZeros();
		if (Math.max(stripped.scale(), 0) > maxScale) {
			errors.add(FieldViolation.of(path + ".amount", "Scale",
					"must have at most " + maxScale + " decimals for " + currency));
		}
		else if (stripped.precision() - stripped.scale() > MAX_INTEGER_DIGITS) {
			errors.add(FieldViolation.of(path + ".amount", "Range", "is too large"));
		}
		return errors;
	}

}
