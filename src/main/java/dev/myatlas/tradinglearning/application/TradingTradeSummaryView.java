package dev.myatlas.tradinglearning.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.shared.money.MoneyJson;
import dev.myatlas.tradinglearning.domain.TradeMode;
import dev.myatlas.tradinglearning.domain.TradeSummaryCalculator.CurrencySummary;

/** The deterministic summary of the owner's trades per currency, with a disclaimer; currencies are never converted. */
@Schema(name = "TradingTradeSummary")
public record TradingTradeSummaryView(@Schema(requiredMode = RequiredMode.REQUIRED) TradeMode mode,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "Earliest openedOn included, as requested") LocalDate from,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "Latest openedOn included, as requested") LocalDate to,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "One entry per currency of the selected trades, ordered by currency") List<Currency> currencies,
		@Schema(requiredMode = RequiredMode.REQUIRED) String disclaimer) {

	public static final String DISCLAIMER = "A learning record, not investment advice. Results are calculated from "
			+ "what you entered, are not part of your finances and do not predict future performance.";

	static TradingTradeSummaryView of(TradeMode mode, LocalDate from, LocalDate to, List<CurrencySummary> summaries) {
		return new TradingTradeSummaryView(mode, from, to, summaries.stream().map(Currency::of).toList(), DISCLAIMER);
	}

	/** The figures of the trades in one currency. */
	@Schema(name = "TradingTradeSummaryCurrency")
	public record Currency(@Schema(requiredMode = RequiredMode.REQUIRED, example = "EUR") String currency,
			@Schema(requiredMode = RequiredMode.REQUIRED) int closedTrades,
			@Schema(requiredMode = RequiredMode.REQUIRED, description = "Closed trades with result > 0") int wins,
			@Schema(requiredMode = RequiredMode.REQUIRED, description = "Closed trades with result < 0") int losses,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true, example = "60.00",
					description = "wins / closedTrades x 100, 2 decimals; null without closed trades") BigDecimal winRatePercent,
			@Schema(requiredMode = RequiredMode.REQUIRED,
					description = "Sum of the closed trades' results") MoneyJson totalResult,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
					description = "totalResult / closedTrades; null without closed trades") MoneyJson averageResult,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true, example = "0.85",
					description = "Mean R-multiple of the closed trades with a stop, 2 decimals; null if none") BigDecimal averageRMultiple,
			@Schema(requiredMode = RequiredMode.REQUIRED) int openTrades) {

		static Currency of(CurrencySummary summary) {
			return new Currency(summary.currency(), summary.closedTrades(), summary.wins(), summary.losses(),
					summary.winRatePercent(),
					TradingPaperTradeView.money(summary.totalResult(), summary.currency()),
					TradingPaperTradeView.money(summary.averageResult(), summary.currency()),
					summary.averageRMultiple(), summary.openTrades());
		}

	}

}
