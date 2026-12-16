package dev.myatlas.goals.application;

import java.math.BigDecimal;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import dev.myatlas.goals.ProgressPolicy;
import dev.myatlas.goals.domain.GoalPriority;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.shared.time.PlannedDate;
import dev.myatlas.shared.validation.Range;

/** {@code POST /goals}: only {@code title} and {@code primaryAreaKey} are required (API-CONTRACT §9.5). */
@Schema(name = "GoalCreateRequest")
public record GoalCreateRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 200, example = "Master's degree") @NotBlank @Size(
				max = 200) String title,
		@Schema(nullable = true, maxLength = 2000) @Size(max = 2000) String outcome,
		@Schema(nullable = true, maxLength = 2000) @Size(max = 2000) String description,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "CAREER") @NotNull IkigaiAreaKey primaryAreaKey,
		@Schema(nullable = true) @Size(max = 6) List<@Valid SecondaryArea> secondaryAreas,
		@Schema(nullable = true) GoalPriority priority,
		@Schema(nullable = true, description = "Default DRAFT") SettableGoalStatus status,
		@Schema(nullable = true) @Valid PlannedDate startDate,
		@Schema(nullable = true) @Valid PlannedDate targetDate,
		@Schema(nullable = true) @Min(0) @Max(10080) Integer expectedWeeklyEffortMinutes,
		@Schema(nullable = true, description = "Default DERIVED") ProgressPolicy progressPolicy,
		@Schema(nullable = true, description = "Only with progressPolicy MANUAL") @Range(min = "0", max = "100",
				maxScale = 1) BigDecimal manualProgressPercent) {
}
