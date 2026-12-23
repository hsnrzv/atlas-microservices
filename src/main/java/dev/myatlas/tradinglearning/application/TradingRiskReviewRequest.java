package dev.myatlas.tradinglearning.application;

import java.math.BigDecimal;
import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code POST /trading/risk-reviews} and {@code PUT /trading/risk-reviews/{riskReviewId}} (full replacement). */
@Schema(name = "TradingRiskReviewRequest")
public record TradingRiskReviewRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "Not in the future") @NotNull LocalDate reviewedOn,
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "Not in the future") @NotNull LocalDate periodFrom,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "Not before periodFrom, not in the future") @NotNull LocalDate periodTo,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "Whether the owner followed their own rules in the period") @NotNull Boolean rulesFollowed,
		@Schema(nullable = true, example = "1.5", minimum = "0", maximum = "100",
				description = "The owner's own rule for the maximum risk per trade, in percent; never suggested")
		@DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal maxRiskPerTradePercent,
		@Schema(nullable = true, maxLength = 4000) @Size(max = 4000) String notes) {
}
