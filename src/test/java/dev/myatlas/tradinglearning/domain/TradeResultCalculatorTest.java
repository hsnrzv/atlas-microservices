package dev.myatlas.tradinglearning.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class TradeResultCalculatorTest {

	@Test
	void longTradeResultIsExitMinusEntryTimesQuantityMinusFees() {
		TradeResultCalculator.Result result = calculate(TradeDirection.LONG, "100", "110", "2", "95", "1");
		assertThat(result.result()).isEqualByComparingTo("19");
		assertThat(result.result().scale()).isEqualTo(TradeResultCalculator.AMOUNT_SCALE);
		assertThat(result.resultPercent()).isEqualTo(new BigDecimal("9.50"));
		assertThat(result.initialRisk()).isEqualByComparingTo("10");
		assertThat(result.rMultiple()).isEqualTo(new BigDecimal("1.90"));
		assertThat(result.isWin()).isTrue();
	}

	@Test
	void shortTradeGainsWhenThePriceFalls() {
		TradeResultCalculator.Result win = calculate(TradeDirection.SHORT, "100", "90", "3", "105", null);
		assertThat(win.result()).isEqualByComparingTo("30");
		assertThat(win.resultPercent()).isEqualTo(new BigDecimal("10.00"));
		assertThat(win.initialRisk()).isEqualByComparingTo("15");
		assertThat(win.rMultiple()).isEqualTo(new BigDecimal("2.00"));

		TradeResultCalculator.Result loss = calculate(TradeDirection.SHORT, "100", "110", "1", null, "0.5");
		assertThat(loss.result()).isEqualByComparingTo("-10.5");
		assertThat(loss.resultPercent()).isEqualTo(new BigDecimal("-10.50"));
		assertThat(loss.isLoss()).isTrue();
	}

	@Test
	void openTradesHaveOnlyTheirInitialRisk() {
		TradeResultCalculator.Result open = calculate(TradeDirection.LONG, "50.25", null, "4", "49.75", "2");
		assertThat(open.result()).isNull();
		assertThat(open.resultPercent()).isNull();
		assertThat(open.rMultiple()).isNull();
		assertThat(open.initialRisk()).isEqualByComparingTo("2");
		assertThat(open.isWin()).isFalse();
		assertThat(open.isLoss()).isFalse();
	}

	@Test
	void withoutAStopThereIsNoRiskOrRMultiple() {
		TradeResultCalculator.Result result = calculate(TradeDirection.LONG, "100", "100", "1", null, "1");
		assertThat(result.result()).isEqualByComparingTo("-1");
		assertThat(result.initialRisk()).isNull();
		assertThat(result.rMultiple()).isNull();
	}

	@Test
	void ratiosAreRoundedHalfEvenFromUnroundedValues() {
		TradeResultCalculator.Result result = calculate(TradeDirection.LONG, "3", "4", "1", "0.000001", null);
		assertThat(result.resultPercent()).isEqualTo(new BigDecimal("33.33"));
		assertThat(result.rMultiple()).isEqualTo(new BigDecimal("0.33"));
		TradeResultCalculator.Result fine = calculate(TradeDirection.LONG, "1.000001", "1.000002", "0.5", null, null);
		assertThat(fine.result()).isEqualTo(new BigDecimal("0.0000"));
		assertThat(fine.isWin()).isFalse();
	}

	private static TradeResultCalculator.Result calculate(TradeDirection direction, String entry, String exit,
			String quantity, String stop, String fees) {
		return TradeResultCalculator.calculate(direction, new BigDecimal(entry),
				exit == null ? null : new BigDecimal(exit), new BigDecimal(quantity),
				stop == null ? null : new BigDecimal(stop), fees == null ? null : new BigDecimal(fees));
	}

}
