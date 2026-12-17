package dev.myatlas.finance.application;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import dev.myatlas.finance.ImpactCategory;
import dev.myatlas.shared.money.Frequency;
import dev.myatlas.shared.money.MoneyJson;
import dev.myatlas.shared.time.PlannedDate;

/** {@code POST /finance/goal-impacts} (API-CONTRACT §9.8). */
@Schema(name = "GoalImpactCreateRequest")
public record GoalImpactCreateRequest(@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull UUID goalId,
		@Schema(nullable = true, description = "A node of the goal") UUID nodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 200, example = "Tuition") @NotBlank @Size(
				max = 200) String title,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull ImpactCategory category,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid MoneyJson money,
		@Schema(nullable = true) @Valid MoneyRangeJson confidence,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull Frequency frequency,
		@Schema(nullable = true, description = "CUSTOM only: 1 to 120 items summing to money") @Size(
				max = GoalImpactRules.MAX_SCHEDULE_ITEMS) List<@Valid @NotNull ScheduleItemJson> schedule,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid PlannedDate effectiveFrom,
		@Schema(nullable = true) @Valid PlannedDate effectiveTo,
		@Schema(nullable = true, description = "Default PLANNED") SettableImpactState state,
		@Schema(nullable = true, maxLength = 2000) @Size(max = 2000) String notes,
		@Schema(nullable = true, maxLength = 40, description = GoalImpactRules.ACCOUNT_CATEGORY) @Size(
				max = 40) String accountCategory) {
}
