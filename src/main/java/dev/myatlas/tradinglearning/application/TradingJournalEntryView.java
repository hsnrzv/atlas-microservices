package dev.myatlas.tradinglearning.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.tradinglearning.domain.JournalEntryKind;
import dev.myatlas.tradinglearning.domain.TradingJournalEntry;

/** A journal entry: a study note, reflection or rule change. */
@Schema(name = "TradingJournalEntry")
public record TradingJournalEntryView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate occurredOn,
		@Schema(requiredMode = RequiredMode.REQUIRED) JournalEntryKind kind,
		@Schema(requiredMode = RequiredMode.REQUIRED) String title,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String body,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Integer studyMinutes,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "Cleared when the topic is deleted") UUID tradingTopicId,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static TradingJournalEntryView of(TradingJournalEntry entry) {
		return new TradingJournalEntryView(entry.getId(), entry.getOccurredOn(), entry.getKind(), entry.getTitle(),
				entry.getBody(), entry.getStudyMinutes(), entry.getTopicId(), entry.getCreatedAt(),
				entry.getUpdatedAt(), entry.getVersion());
	}

}
