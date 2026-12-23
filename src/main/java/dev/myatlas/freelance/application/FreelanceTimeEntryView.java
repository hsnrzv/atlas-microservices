package dev.myatlas.freelance.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.freelance.domain.FreelanceTimeEntry;

/** Minutes worked on a project on one day. */
@Schema(name = "FreelanceTimeEntry")
public record FreelanceTimeEntryView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) UUID projectId,
		@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate occurredOn,
		@Schema(requiredMode = RequiredMode.REQUIRED) int durationMinutes,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String note,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static FreelanceTimeEntryView of(FreelanceTimeEntry entry) {
		return new FreelanceTimeEntryView(entry.getId(), entry.getProjectId(), entry.getOccurredOn(),
				entry.getDurationMinutes(), entry.getNote(), entry.getCreatedAt(), entry.getUpdatedAt(),
				entry.getVersion());
	}

}
