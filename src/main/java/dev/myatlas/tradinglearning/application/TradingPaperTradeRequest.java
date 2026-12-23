package dev.myatlas.tradinglearning.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import dev.myatlas.shared.validation.IsoCurrency;
import dev.myatlas.tradinglearning.domain.TradeDirection;
import dev.myatlas.tradinglearning.domain.TradeMode;

/**
 * {@code POST /trading/trades} and {@code PUT /trading/trades/{paperTradeId}} (full replacement). Prices, quantity and
 * fees are decimal strings as the owner entered them; nothing is looked up.
 */
@Schema(name = "TradingPaperTradeRequest")
public record TradingPaperTradeRequest(
		@Schema(nullable = true, description = "Default PAPER; REAL is a journal record of a real trade only") TradeMode mode,
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 60,
				description = "Free text; never looked up or priced", example = "DAX") @NotBlank @Size(
						max = 60) String instrument,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull TradeDirection direction,
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "Not in the future") @NotNull LocalDate openedOn,
		@Schema(nullable = true,
				description = "Not before openedOn, not in the future; together with exitPrice or not at all") LocalDate closedOn,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "18250.5", description = "> 0, at most 6 decimals")
		@NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 13, fraction = 6) BigDecimal entryPrice,
		@Schema(nullable = true, example = "18410", description = "> 0; required iff closedOn is set")
		@DecimalMin(value = "0", inclusive = false) @Digits(integer = 13, fraction = 6) BigDecimal exitPrice,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "2", description = "> 0, at most 6 decimals")
		@NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 13, fraction = 6) BigDecimal quantity,
		@Schema(nullable = true, example = "18100",
				description = "The owner's stop: below the entry for LONG, above it for SHORT")
		@DecimalMin(value = "0", inclusive = false) @Digits(integer = 13, fraction = 6) BigDecimal stopPrice,
		@Schema(nullable = true, example = "4.50", description = ">= 0 in the trade currency, at most 4 decimals")
		@DecimalMin("0") @Digits(integer = 15, fraction = 4) BigDecimal fees,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "EUR", pattern = "^[A-Z]{3}$") @NotNull @IsoCurrency String currency,
		@Schema(nullable = true, maxLength = 160) @Size(max = 160) String setup,
		@Schema(nullable = true, maxLength = 4000) @Size(max = 4000) String rationale,
		@Schema(nullable = true, maxLength = 4000) @Size(max = 4000) String lessons,
		@Schema(nullable = true, description = "One of the owner's trading topics") UUID tradingTopicId) {
}
