package dev.myatlas.finance.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.finance.ImpactCategory;
import dev.myatlas.finance.ImpactState;
import dev.myatlas.finance.domain.GoalImpact;
import dev.myatlas.shared.money.Frequency;
import dev.myatlas.shared.money.MoneyJson;
import dev.myatlas.shared.time.PlannedDate;

/** A goal's planned financial impact (API-CONTRACT §9.8). */
@Schema(name = "GoalImpact")
public record GoalImpactView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId, @Schema(nullable = true) UUID nodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED) String title,
		@Schema(requiredMode = RequiredMode.REQUIRED) ImpactCategory category,
		@Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson money,
		@Schema(nullable = true) MoneyRangeJson confidence,
		@Schema(requiredMode = RequiredMode.REQUIRED) Frequency frequency,
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "Empty unless frequency is CUSTOM") List<ScheduleItemJson> schedule,
		@Schema(requiredMode = RequiredMode.REQUIRED) PlannedDate effectiveFrom,
		@Schema(nullable = true) PlannedDate effectiveTo,
		@Schema(requiredMode = RequiredMode.REQUIRED) ImpactState state,
		@Schema(nullable = true) Instant realizedAt, @Schema(nullable = true) String notes,
		@Schema(nullable = true) String accountCategory,
		@Schema(nullable = true, description = "The actual baseline item a realised impact created or linked") BaselineItemRef baselineItem,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static GoalImpactView of(GoalImpact impact, BaselineItemRef baselineItem) {
		MoneyRangeJson confidence = impact.getLow() == null ? null
				: new MoneyRangeJson(MoneyJson.of(impact.getLow()), MoneyJson.of(impact.getHigh()));
		return new GoalImpactView(impact.getId(), impact.getGoalId(), impact.getNodeId(), impact.getTitle(),
				impact.getCategory(), MoneyJson.of(impact.getMoney()), confidence, impact.getFrequency(),
				impact.getSchedule().stream().map(ScheduleItemJson::of).toList(), impact.getEffectiveFrom(),
				impact.getEffectiveTo(), impact.getState(), impact.getRealizedAt(), impact.getNotes(),
				impact.getAccountCategory(), baselineItem, impact.getCreatedAt(), impact.getUpdatedAt(),
				impact.getVersion());
	}

	/** A baseline item by list and id. */
	@Schema(name = "BaselineItemRef")
	public record BaselineItemRef(@Schema(requiredMode = RequiredMode.REQUIRED) BaselineItemType type,
			@Schema(requiredMode = RequiredMode.REQUIRED) UUID id) {
	}

	/** The baseline list an item belongs to. */
	public enum BaselineItemType {
		INCOME_SOURCE, EXPENSE, SAVING_POSITION
	}

}
