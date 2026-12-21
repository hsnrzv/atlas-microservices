package dev.myatlas.capacity.application;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code PUT /capacity/plans/{goalId}}: replaces all entries of the goal's time plan. */
@Schema(name = "CapacityTimePlanRequest")
public record PlanRequest(@Schema(requiredMode = RequiredMode.REQUIRED)
		@NotNull @Size(max = PlanService.MAX_ENTRIES) List<@NotNull @Valid PlanEntryRequest> entries) {
}
