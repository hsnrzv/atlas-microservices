package dev.myatlas.tradinglearning.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.shared.money.CurrencyCode;
import dev.myatlas.shared.money.Money;
import dev.myatlas.shared.money.MoneyJson;
import dev.myatlas.tradinglearning.domain.TradeDirection;
import dev.myatlas.tradinglearning.domain.TradeMode;
import dev.myatlas.tradinglearning.domain.TradeResultCalculator;
import dev.myatlas.tradinglearning.domain.TradingPaperTrade;

/** A logged trade with its derived result; a learning record, not advice, and never part of finance. */
@Schema(name = "TradingPaperTrade")
public record TradingPaperTradeView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) TradeMode mode,
		@Schema(requiredMode = RequiredMode.REQUIRED) String instrument,
		@Schema(requiredMode = RequiredMode.REQUIRED) TradeDirection direction,
		@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate openedOn,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) LocalDate closedOn,
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "closedOn is null") boolean open,
		@Schema(requiredMode = RequiredMode.REQUIRED) BigDecimal entryPrice,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) BigDecimal exitPrice,
		@Schema(requiredMode = RequiredMode.REQUIRED) BigDecimal quantity,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) BigDecimal stopPrice,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) BigDecimal fees,
		@Schema(requiredMode = RequiredMode.REQUIRED) String currency,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String setup,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String rationale,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String lessons,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "Cleared when the topic is deleted") UUID tradingTopicId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "(exit - entry) x quantity x (+1 LONG / -1 SHORT) - fees; null while open") MoneyJson result,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true, example = "1.75",
				description = "result / (entry x quantity) x 100, 2 decimals; null while open") BigDecimal resultPercent,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "|entry - stop| x quantity; null without a stop") MoneyJson initialRisk,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true, example = "1.07",
				description = "result / initialRisk, 2 decimals; null while open or without a stop") BigDecimal rMultiple,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static TradingPaperTradeView of(TradingPaperTrade trade) {
		TradeResultCalculator.Result result = trade.result();
		return new TradingPaperTradeView(trade.getId(), trade.getMode(), trade.getInstrument(), trade.getDirection(),
				trade.getOpenedOn(), trade.getClosedOn(), trade.isOpen(), plain(trade.getEntryPrice()),
				plain(trade.getExitPrice()), plain(trade.getQuantity()), plain(trade.getStopPrice()),
				plain(trade.getFees()), trade.getCurrency(), trade.getSetup(), trade.getRationale(),
				trade.getLessons(), trade.getTopicId(), money(result.result(), trade.getCurrency()),
				result.resultPercent(), money(result.initialRisk(), trade.getCurrency()), result.rMultiple(),
				trade.getCreatedAt(), trade.getUpdatedAt(), trade.getVersion());
	}

	static MoneyJson money(BigDecimal amount, String currency) {
		return amount == null ? null : MoneyJson.of(new Money(amount, CurrencyCode.of(currency)));
	}

	/** Stored decimals without the column's trailing zeros ({@code 18250.500000} → {@code 18250.5}). */
	private static BigDecimal plain(BigDecimal value) {
		if (value == null) {
			return null;
		}
		BigDecimal stripped = value.stripTrailingZeros();
		return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
	}

}
