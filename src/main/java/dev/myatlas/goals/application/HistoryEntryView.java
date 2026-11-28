package dev.myatlas.goals.application;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** One change-log entry; {@code system} changes were derived (e.g. Waypoint status, FQ-18). */
@Schema(name = "GoalChange")
public record HistoryEntryView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID nodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "NODE_STATUS_CHANGED") String changeType,
		@Schema(requiredMode = RequiredMode.REQUIRED) Map<String, Object> details,
		@Schema(requiredMode = RequiredMode.REQUIRED) boolean system,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant occurredAt) {
}
