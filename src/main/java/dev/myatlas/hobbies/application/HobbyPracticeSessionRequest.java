package dev.myatlas.hobbies.application;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * {@code POST /hobbies/{hobbyId}/sessions} and {@code PUT /hobbies/{hobbyId}/sessions/{practiceSessionId}} (full
 * replacement).
 */
@Schema(name = "HobbyPracticeSessionRequest")
public record HobbyPracticeSessionRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "2026-03-01",
				description = "Not in the future") @NotNull LocalDate occurredOn,
		@Schema(requiredMode = RequiredMode.REQUIRED, minimum = "1", maximum = "1440",
				example = "45") @NotNull @Min(1) @Max(1440) Integer durationMinutes,
		@Schema(nullable = true, maxLength = 1000) @Size(max = 1000) String note) {
}
