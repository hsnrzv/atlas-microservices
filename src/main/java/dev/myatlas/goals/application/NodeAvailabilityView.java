package dev.myatlas.goals.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.goals.AvailabilityState;
import dev.myatlas.goals.NodeStatus;

/** Derived lock state of a node; {@code reasons} lists the unsatisfied prerequisites (PLAN-DATABASE §8.2). */
@Schema(name = "NodeAvailability")
public record NodeAvailabilityView(@Schema(requiredMode = RequiredMode.REQUIRED) AvailabilityState state,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<LockReason> reasons,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) LockOverrideInfo override) {

	/** A prerequisite that is neither completed, skipped nor cancelled. */
	@Schema(name = "LockReason")
	public record LockReason(@Schema(requiredMode = RequiredMode.REQUIRED) UUID prerequisiteNodeId,
			@Schema(requiredMode = RequiredMode.REQUIRED) String title,
			@Schema(requiredMode = RequiredMode.REQUIRED) NodeStatus status) {
	}

	/** The active manual override of the node's lock. */
	@Schema(name = "LockOverride")
	public record LockOverrideInfo(@Schema(requiredMode = RequiredMode.REQUIRED) String reason,
			@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt) {
	}

}
