package dev.myatlas.shared.money;

import java.math.BigDecimal;
import java.util.Objects;

import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.ErrorCode;

/**
 * An amount in one currency (API-CONTRACT §5). Amounts are never added across currencies; doing so fails with
 * {@code 422 CURRENCY_MISMATCH}.
 */
public record Money(BigDecimal amount, CurrencyCode currency) {

	/** Largest scale any ISO 4217 currency needs, and the scale of {@code NUMERIC(19,4)} columns. */
	public static final int MAX_SCALE = 4;

	public Money {
		Objects.requireNonNull(amount, "amount");
		Objects.requireNonNull(currency, "currency");
		if (amount.scale() > MAX_SCALE) {
			throw new IllegalArgumentException("At most " + MAX_SCALE + " decimals are allowed");
		}
	}

	public static Money of(String amount, String currency) {
		return new Money(new BigDecimal(amount), CurrencyCode.of(currency));
	}

	public static Money zero(CurrencyCode currency) {
		return new Money(BigDecimal.ZERO, currency);
	}

	public Money add(Money other) {
		requireSameCurrency(other);
		return new Money(amount.add(other.amount), currency);
	}

	public Money subtract(Money other) {
		requireSameCurrency(other);
		return new Money(amount.subtract(other.amount), currency);
	}

	public boolean isNegative() {
		return amount.signum() < 0;
	}

	private void requireSameCurrency(Money other) {
		if (!currency.equals(other.currency)) {
			throw AtlasException.of(ErrorCode.CURRENCY_MISMATCH,
					"Amounts in " + currency + " and " + other.currency + " cannot be combined.");
		}
	}

}
