package dev.myatlas.shared.money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.ErrorCode;
import org.junit.jupiter.api.Test;

class MoneyTest {

	@Test
	void addsAndSubtractsInOneCurrency() {
		Money sum = Money.of("10.50", "EUR").add(Money.of("2.25", "EUR"));
		assertThat(sum.amount()).isEqualByComparingTo("12.75");
		assertThat(Money.of("1", "EUR").subtract(Money.of("3", "EUR")).isNegative()).isTrue();
		assertThat(Money.zero(CurrencyCode.EUR).isNegative()).isFalse();
	}

	@Test
	void rejectsCurrencyMixing() {
		assertThatThrownBy(() -> Money.of("1", "EUR").add(Money.of("1", "USD")))
			.isInstanceOfSatisfying(AtlasException.class,
					ex -> assertThat(ex.code()).isEqualTo(ErrorCode.CURRENCY_MISMATCH));
	}

	@Test
	void validatesCodesAndScale() {
		assertThat(CurrencyCode.isValid("EUR")).isTrue();
		assertThat(CurrencyCode.isValid("eur")).isFalse();
		assertThat(CurrencyCode.isValid("XYZ")).isFalse();
		assertThat(CurrencyCode.isValid(null)).isFalse();
		assertThat(CurrencyCode.of("CHF")).hasToString("CHF");
		assertThatThrownBy(() -> CurrencyCode.of("EURO")).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> Money.of("1.00001", "EUR")).isInstanceOf(IllegalArgumentException.class);
	}

}
