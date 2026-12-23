package dev.myatlas.hobbies.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.hobbies.domain.HobbyPracticeSession;

/** A logged practice session. */
@Schema(name = "HobbyPracticeSession")
public record HobbyPracticeSessionView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) UUID hobbyId,
		@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate occurredOn,
		@Schema(requiredMode = RequiredMode.REQUIRED) int durationMinutes,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String note,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static HobbyPracticeSessionView of(HobbyPracticeSession session) {
		return new HobbyPracticeSessionView(session.getId(), session.getHobbyId(), session.getOccurredOn(),
				session.getDurationMinutes(), session.getNote(), session.getCreatedAt(), session.getUpdatedAt(),
				session.getVersion());
	}

}
