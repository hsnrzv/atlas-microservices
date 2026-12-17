package dev.myatlas.capacity.application;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.capacity.domain.TimePlan;

/** A goal's time plan: goal-level entries first, then by period start; version 0 and empty before the first write. */
@Schema(name = "CapacityTimePlan")
public record PlanView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<Entry> entries,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	/** Planned minutes per week for the goal ({@code nodeId} null) or a node, from {@code periodFrom} on. */
	@Schema(name = "CapacityTimePlanEntry")
	public record Entry(@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID nodeId,
			@Schema(requiredMode = RequiredMode.REQUIRED) int minutesPerWeek,
			@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate periodFrom,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) LocalDate periodTo,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String notes) {

		static Entry of(TimePlan entry) {
			return new Entry(entry.getNodeId(), entry.getMinutesPerWeek(), entry.getPeriodFrom(), entry.getPeriodTo(),
					entry.getNotes());
		}

	}

}
