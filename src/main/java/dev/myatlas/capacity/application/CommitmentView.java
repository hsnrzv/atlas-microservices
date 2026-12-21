package dev.myatlas.capacity.application;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.capacity.domain.CommitmentRecurrence;
import dev.myatlas.capacity.domain.TimeCommitment;

/** A fixed weekly or one-time time commitment. */
@Schema(name = "CapacityCommitment")
public record CommitmentView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) String title,
		@Schema(requiredMode = RequiredMode.REQUIRED) CommitmentRecurrence recurrence,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) DayOfWeek dayOfWeek,
		@Schema(requiredMode = RequiredMode.REQUIRED) int minutes,
		@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate effectiveFrom,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) LocalDate effectiveTo,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String notes,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static CommitmentView of(TimeCommitment commitment) {
		return new CommitmentView(commitment.getId(), commitment.getTitle(), commitment.getRecurrence(),
				commitment.getDayOfWeek(), commitment.getMinutes(), commitment.getEffectiveFrom(),
				commitment.getEffectiveTo(), commitment.getNotes(), commitment.getCreatedAt(),
				commitment.getUpdatedAt(), commitment.getVersion());
	}

}
