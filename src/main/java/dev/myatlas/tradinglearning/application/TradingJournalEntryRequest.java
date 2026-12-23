package dev.myatlas.tradinglearning.application;

import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import dev.myatlas.tradinglearning.domain.JournalEntryKind;

/** {@code POST /trading/journal} and {@code PUT /trading/journal/{journalEntryId}} (full replacement). */
@Schema(name = "TradingJournalEntryRequest")
public record TradingJournalEntryRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "Not in the future") @NotNull LocalDate occurredOn,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull JournalEntryKind kind,
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 160,
				example = "Read about position sizing") @NotBlank @Size(max = 160) String title,
		@Schema(nullable = true, maxLength = 8000) @Size(max = 8000) String body,
		@Schema(nullable = true, minimum = "1", maximum = "1440",
				description = "Minutes studied on that day") @Min(1) @Max(1440) Integer studyMinutes,
		@Schema(nullable = true, description = "One of the owner's trading topics") UUID tradingTopicId) {
}
