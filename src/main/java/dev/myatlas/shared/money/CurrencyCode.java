package dev.myatlas.shared.money;

import java.util.Currency;
import java.util.Objects;
import java.util.regex.Pattern;

/** An ISO 4217 alphabetic currency code such as {@code EUR}. */
public record CurrencyCode(String value) {

	private static final Pattern FORMAT = Pattern.compile("^[A-Z]{3}$");

	public static final CurrencyCode EUR = new CurrencyCode("EUR");

	public CurrencyCode {
		Objects.requireNonNull(value, "value");
		if (!isValid(value)) {
			throw new IllegalArgumentException("Not an ISO 4217 currency code: " + value);
		}
	}

	public static CurrencyCode of(String value) {
		return new CurrencyCode(value);
	}

	/** {@code true} for a known ISO 4217 alphabetic code. */
	public static boolean isValid(String value) {
		if (value == null || !FORMAT.matcher(value).matches()) {
			return false;
		}
		try {
			Currency.getInstance(value);
			return true;
		}
		catch (IllegalArgumentException ex) {
			return false;
		}
	}

	@Override
	public String toString() {
		return value;
	}

}
