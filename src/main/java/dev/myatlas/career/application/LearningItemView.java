package dev.myatlas.career.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.career.domain.LearningItem;
import dev.myatlas.career.domain.LearningItemKind;
import dev.myatlas.career.domain.LearningItemStatus;
import dev.myatlas.shared.money.MoneyJson;
import dev.myatlas.shared.time.PlannedDate;

/** A learning item. */
@Schema(name = "LearningItem")
public record LearningItemView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) LearningItemKind kind,
		@Schema(requiredMode = RequiredMode.REQUIRED) String title,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String provider,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String url,
		@Schema(requiredMode = RequiredMode.REQUIRED) LearningItemStatus status,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID nodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) PlannedDate targetDate,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) LocalDate completedOn,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) MoneyJson cost,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String prerequisites,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String notes,
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "Sorted") List<UUID> skillIds,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static LearningItemView of(LearningItem item) {
		return new LearningItemView(item.getId(), item.getKind(), item.getTitle(), item.getProvider(), item.getUrl(),
				item.getStatus(), item.getGoalLink().goalId(), item.getGoalLink().nodeId(), item.getTargetDate(),
				item.getCompletedOn(), MoneyJson.of(item.getCost()), item.getPrerequisites(), item.getNotes(),
				item.getSkillIds().stream().sorted().toList(), item.getCreatedAt(), item.getUpdatedAt(),
				item.getVersion());
	}

}
