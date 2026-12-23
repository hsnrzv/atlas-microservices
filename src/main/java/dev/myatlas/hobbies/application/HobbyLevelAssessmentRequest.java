package dev.myatlas.hobbies.application;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code POST /hobbies/{hobbyId}/assessments}: a dated self-assessment. */
@Schema(name = "HobbyLevelAssessmentRequest")
public record HobbyLevelAssessmentRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, minimum = "1", maximum = "5",
				description = "1 beginner to 5 expert") @NotNull @Min(1) @Max(5) Integer level,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "2026-03-01",
				description = "Not in the future") @NotNull LocalDate assessedOn,
		@Schema(nullable = true, maxLength = 1000) @Size(max = 1000) String note) {
}
