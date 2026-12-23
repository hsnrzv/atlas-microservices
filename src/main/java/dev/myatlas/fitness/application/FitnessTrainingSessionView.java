package dev.myatlas.fitness.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.fitness.domain.FitnessTrainingKind;
import dev.myatlas.fitness.domain.FitnessTrainingSession;

/** A logged training session. */
@Schema(name = "FitnessTrainingSession")
public record FitnessTrainingSessionView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate occurredOn,
		@Schema(requiredMode = RequiredMode.REQUIRED) FitnessTrainingKind kind,
		@Schema(requiredMode = RequiredMode.REQUIRED) String title,
		@Schema(requiredMode = RequiredMode.REQUIRED) int durationMinutes,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Integer perceivedEffort,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String note,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static FitnessTrainingSessionView of(FitnessTrainingSession session) {
		return new FitnessTrainingSessionView(session.getId(), session.getOccurredOn(), session.getKind(),
				session.getTitle(), session.getDurationMinutes(), session.getPerceivedEffort(), session.getNote(),
				session.getCreatedAt(), session.getUpdatedAt(), session.getVersion());
	}

}
