package dev.myatlas.tradinglearning.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.myatlas.tradinglearning.domain.TradeSummaryCalculator.CurrencySummary;

class TradeSummaryCalculatorTest {

	@Test
	void summarisesPerCurrencyWithoutConverting() {
		List<CurrencySummary> summaries = TradeSummaryCalculator.summarise(List.of(
				trade("USD", TradeDirection.LONG, "10", "12", "1", null),
				trade("EUR", TradeDirection.LONG, "100", "110", "1", "95"),
				trade("EUR", TradeDirection.SHORT, "100", "104", "1", "102"),
				trade("EUR", TradeDirection.LONG, "100", "100", "1", null),
				trade("EUR", TradeDirection.LONG, "100", null, "1", "90")));

		assertThat(summaries).extracting(CurrencySummary::currency).containsExactly("EUR", "USD");
		CurrencySummary eur = summaries.getFirst();
		assertThat(eur.closedTrades()).isEqualTo(3);
		assertThat(eur.wins()).isOne();
		assertThat(eur.losses()).isOne();
		assertThat(eur.openTrades()).isOne();
		assertThat(eur.winRatePercent()).isEqualTo(new BigDecimal("33.33"));
		assertThat(eur.totalResult()).isEqualByComparingTo("6");
		assertThat(eur.averageResult()).isEqualTo(new BigDecimal("2.0000"));
		// R-multiples 2.00 and -2.00 over the two closed trades with a stop; the open one does not count.
		assertThat(eur.averageRMultiple()).isEqualTo(new BigDecimal("0.00"));

		CurrencySummary usd = summaries.get(1);
		assertThat(usd.totalResult()).isEqualByComparingTo("2");
		assertThat(usd.winRatePercent()).isEqualTo(new BigDecimal("100.00"));
		assertThat(usd.averageRMultiple()).isNull();
	}

	@Test
	void onlyOpenTradesHaveNoRatesOrAverages() {
		CurrencySummary summary = TradeSummaryCalculator
			.summarise(List.of(trade("EUR", TradeDirection.LONG, "100", null, "1", "90")))
			.getFirst();
		assertThat(summary.closedTrades()).isZero();
		assertThat(summary.openTrades()).isOne();
		assertThat(summary.winRatePercent()).isNull();
		assertThat(summary.totalResult()).isEqualByComparingTo("0");
		assertThat(summary.averageResult()).isNull();
		assertThat(summary.averageRMultiple()).isNull();
		assertThat(TradeSummaryCalculator.summarise(List.of())).isEmpty();
	}

	private static TradingPaperTrade trade(String currency, TradeDirection direction, String entry, String exit,
			String quantity, String stop) {
		LocalDate opened = LocalDate.of(2026, 3, 2);
		return new TradingPaperTrade(UUID.randomUUID(),
				new TradingPaperTrade.Values(TradeMode.PAPER, "Instrument", direction, opened,
						exit == null ? null : opened.plusDays(1), new BigDecimal(entry),
						exit == null ? null : new BigDecimal(exit), new BigDecimal(quantity),
						stop == null ? null : new BigDecimal(stop), null, currency, null, null, null, null),
				Instant.parse("2026-03-02T10:00:00Z"));
	}

}
