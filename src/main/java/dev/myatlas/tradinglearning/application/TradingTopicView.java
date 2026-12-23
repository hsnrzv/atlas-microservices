package dev.myatlas.tradinglearning.application;

import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.tradinglearning.domain.TradingTopic;
import dev.myatlas.tradinglearning.domain.TradingTopicArea;
import dev.myatlas.tradinglearning.domain.TradingTopicStatus;

/** A trading topic with the study minutes of its journal entries. */
@Schema(name = "TradingTopic")
public record TradingTopicView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) String name,
		@Schema(requiredMode = RequiredMode.REQUIRED) TradingTopicArea area,
		@Schema(requiredMode = RequiredMode.REQUIRED) TradingTopicStatus status,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Integer selfAssessedLevel,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID nodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String notes,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "Sum of studyMinutes of the journal entries linked to the topic") long studyMinutes,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static TradingTopicView of(TradingTopic topic, long studyMinutes) {
		return new TradingTopicView(topic.getId(), topic.getName(), topic.getArea(), topic.getStatus(),
				topic.getSelfAssessedLevel(), topic.getGoalLink().goalId(), topic.getGoalLink().nodeId(),
				topic.getNotes(), studyMinutes, topic.getCreatedAt(), topic.getUpdatedAt(), topic.getVersion());
	}

}
