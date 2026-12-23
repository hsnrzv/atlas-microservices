package dev.myatlas.tradinglearning.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Summarises trades per currency (pure and deterministic; currencies are never converted or combined): closed and
 * open trades, wins ({@code result > 0}), losses ({@code result < 0}), the win rate over closed trades, the total and
 * average result (sums of the rounded trade results) and the average R-multiple over closed trades with a stop.
 * Currencies are ordered by code.
 */
public final class TradeSummaryCalculator {

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	private TradeSummaryCalculator() {
	}

	public static List<CurrencySummary> summarise(List<TradingPaperTrade> trades) {
		Map<String, Accumulator> byCurrency = new TreeMap<>();
		for (TradingPaperTrade trade : trades) {
			byCurrency.computeIfAbsent(trade.getCurrency(), currency -> new Accumulator()).add(trade.result());
		}
		List<CurrencySummary> result = new ArrayList<>();
		byCurrency.forEach((currency, accumulator) -> result.add(accumulator.summary(currency)));
		return result;
	}

	/**
	 * One currency's figures; {@code winRatePercent} and {@code averageResult} are {@code null} without closed trades,
	 * {@code averageRMultiple} without closed trades that have a stop.
	 */
	public record CurrencySummary(String currency, int closedTrades, int wins, int losses, BigDecimal winRatePercent,
			BigDecimal totalResult, BigDecimal averageResult, BigDecimal averageRMultiple, int openTrades) {
	}

	private static final class Accumulator {

		private int closed;

		private int wins;

		private int losses;

		private int open;

		private BigDecimal total = BigDecimal.ZERO.setScale(TradeResultCalculator.AMOUNT_SCALE);

		private int withRisk;

		private BigDecimal rMultiples = BigDecimal.ZERO;

		void add(TradeResultCalculator.Result result) {
			if (result.result() == null) {
				open++;
				return;
			}
			closed++;
			wins += result.isWin() ? 1 : 0;
			losses += result.isLoss() ? 1 : 0;
			total = total.add(result.result());
			if (result.rMultiple() != null) {
				withRisk++;
				rMultiples = rMultiples.add(result.rMultiple());
			}
		}

		CurrencySummary summary(String currency) {
			BigDecimal count = BigDecimal.valueOf(closed);
			return new CurrencySummary(currency, closed, wins, losses,
					closed == 0 ? null
							: BigDecimal.valueOf(wins)
								.multiply(HUNDRED)
								.divide(count, TradeResultCalculator.RATIO_SCALE, RoundingMode.HALF_EVEN),
					total,
					closed == 0 ? null
							: total.divide(count, TradeResultCalculator.AMOUNT_SCALE, RoundingMode.HALF_EVEN),
					withRisk == 0 ? null
							: rMultiples.divide(BigDecimal.valueOf(withRisk), TradeResultCalculator.RATIO_SCALE,
									RoundingMode.HALF_EVEN),
					open);
		}

	}

}
