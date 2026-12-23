package dev.myatlas.hobbies.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.hobbies.domain.Hobby;
import dev.myatlas.hobbies.domain.HobbyLevelAssessment;
import dev.myatlas.hobbies.domain.HobbyStatus;

/** A hobby with its derived current level (the latest assessment) and gap to the target level. */
@Schema(name = "Hobby")
public record HobbyView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) String name,
		@Schema(requiredMode = RequiredMode.REQUIRED) int priority,
		@Schema(requiredMode = RequiredMode.REQUIRED) HobbyStatus status,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String desiredOutcome,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Integer targetLevel,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "Level of the latest assessment (by date, then entry)") Integer currentLevel,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) LocalDate lastAssessedOn,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "targetLevel - currentLevel (negative above the target); null unless both are known") Integer levelGap,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Integer targetSessionsPerWeek,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String timeWindows,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID nodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String notes,
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "Latest first") List<Assessment> assessments,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static HobbyView of(Hobby hobby) {
		HobbyLevelAssessment latest = hobby.latestAssessment().orElse(null);
		return new HobbyView(hobby.getId(), hobby.getName(), hobby.getPriority(), hobby.getStatus(),
				hobby.getDesiredOutcome(), hobby.getTargetLevel(), latest == null ? null : latest.getLevel(),
				latest == null ? null : latest.getAssessedOn(), hobby.levelGap(), hobby.getTargetSessionsPerWeek(),
				hobby.getTimeWindows(), hobby.getGoalLink().goalId(), hobby.getGoalLink().nodeId(), hobby.getNotes(),
				hobby.getAssessments().stream().map(Assessment::of).toList(), hobby.getCreatedAt(),
				hobby.getUpdatedAt(), hobby.getVersion());
	}

	/** A dated self-assessment. */
	@Schema(name = "HobbyLevelAssessment")
	public record Assessment(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
			@Schema(requiredMode = RequiredMode.REQUIRED) int level,
			@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate assessedOn,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String note,
			@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt) {

		static Assessment of(HobbyLevelAssessment assessment) {
			return new Assessment(assessment.getId(), assessment.getLevel(), assessment.getAssessedOn(),
					assessment.getNote(), assessment.getCreatedAt());
		}

	}

}
