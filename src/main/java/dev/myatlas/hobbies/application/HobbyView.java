package dev.myatlas.hobbies.application;

import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.hobbies.domain.Hobby;
import dev.myatlas.hobbies.domain.HobbyStatus;

/** A hobby. */
@Schema(name = "Hobby")
public record HobbyView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) String name,
		@Schema(requiredMode = RequiredMode.REQUIRED) int priority,
		@Schema(requiredMode = RequiredMode.REQUIRED) HobbyStatus status,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String desiredOutcome,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Integer targetLevel,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Integer targetSessionsPerWeek,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String timeWindows,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID nodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String notes,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static HobbyView of(Hobby hobby) {
		return new HobbyView(hobby.getId(), hobby.getName(), hobby.getPriority(), hobby.getStatus(),
				hobby.getDesiredOutcome(), hobby.getTargetLevel(), hobby.getTargetSessionsPerWeek(),
				hobby.getTimeWindows(), hobby.getGoalLink().goalId(), hobby.getGoalLink().nodeId(), hobby.getNotes(),
				hobby.getCreatedAt(), hobby.getUpdatedAt(), hobby.getVersion());
	}

}
