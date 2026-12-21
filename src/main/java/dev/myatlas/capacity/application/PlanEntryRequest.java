package dev.myatlas.capacity.application;

import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** One entry of {@code PUT /capacity/plans/{goalId}}: time for the goal ({@code nodeId} null) or one of its nodes. */
@Schema(name = "CapacityTimePlanEntryRequest")
public record PlanEntryRequest(
		@Schema(nullable = true, description = "A node of the goal; null plans the goal as a whole") UUID nodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Min(1) @Max(10080) Integer minutesPerWeek,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "2026-11-02") @NotNull LocalDate periodFrom,
		@Schema(nullable = true, description = "Last day; open-ended if null") LocalDate periodTo,
		@Schema(nullable = true, maxLength = 2000) @Size(max = 2000) String notes) {
}
