package dev.myatlas.tradinglearning.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.tradinglearning.domain.TradingRiskReview;

/** A periodic review of the owner's own risk rules. */
@Schema(name = "TradingRiskReview")
public record TradingRiskReviewView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate reviewedOn,
		@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate periodFrom,
		@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate periodTo,
		@Schema(requiredMode = RequiredMode.REQUIRED) boolean rulesFollowed,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) BigDecimal maxRiskPerTradePercent,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String notes,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static TradingRiskReviewView of(TradingRiskReview review) {
		return new TradingRiskReviewView(review.getId(), review.getReviewedOn(), review.getPeriodFrom(),
				review.getPeriodTo(), review.isRulesFollowed(), review.getMaxRiskPerTradePercent(), review.getNotes(),
				review.getCreatedAt(), review.getUpdatedAt(), review.getVersion());
	}

}
