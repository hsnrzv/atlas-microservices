package dev.myatlas.goals.application;

import java.math.BigDecimal;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import dev.myatlas.goals.NodeType;
import dev.myatlas.goals.ProgressPolicy;
import dev.myatlas.shared.time.PlannedDate;
import dev.myatlas.shared.validation.Range;

/** {@code POST /goals/{goalId}/nodes}; without {@code parentId} the node is top level. Appended to its siblings. */
@Schema(name = "NodeCreateRequest")
public record NodeCreateRequest(@Schema(nullable = true) UUID parentId,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull NodeType nodeType,
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 200, example = "Semester 1") @NotBlank @Size(
				max = 200) String title,
		@Schema(nullable = true, maxLength = 2000) @Size(max = 2000) String outcome,
		@Schema(nullable = true, maxLength = 2000) @Size(max = 2000) String description,
		@Schema(nullable = true) @Valid PlannedDate startDate,
		@Schema(nullable = true) @Valid PlannedDate dueDate,
		@Schema(nullable = true) @Min(0) Integer effortEstimateMinutes,
		@Schema(nullable = true, description = "Default 1") @Range(min = "0", minInclusive = false,
				max = "9999.999", maxScale = 3) BigDecimal progressWeight,
		@Schema(nullable = true, description = "Default DERIVED") ProgressPolicy progressPolicy,
		@Schema(nullable = true, description = "Only with progressPolicy MANUAL") @Range(min = "0", max = "100",
				maxScale = 1) BigDecimal manualProgressPercent) {
}
