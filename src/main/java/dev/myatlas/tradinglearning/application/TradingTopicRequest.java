package dev.myatlas.tradinglearning.application;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import dev.myatlas.tradinglearning.domain.TradingTopicArea;
import dev.myatlas.tradinglearning.domain.TradingTopicStatus;

/** {@code POST /trading/topics} and {@code PUT /trading/topics/{tradingTopicId}} (full replacement). */
@Schema(name = "TradingTopicRequest")
public record TradingTopicRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 120, example = "Position sizing") @NotBlank @Size(
				max = 120) String name,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull TradingTopicArea area,
		@Schema(nullable = true, description = "Default TO_LEARN") TradingTopicStatus status,
		@Schema(nullable = true, minimum = "1", maximum = "5",
				description = "The owner's own judgement: 1 beginner to 5 expert") @Min(1) @Max(5) Integer selfAssessedLevel,
		@Schema(nullable = true) UUID goalId,
		@Schema(nullable = true, description = "A node of goalId, e.g. the learning milestone") UUID nodeId,
		@Schema(nullable = true, maxLength = 4000) @Size(max = 4000) String notes) {
}
