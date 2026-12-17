package dev.myatlas.capacity.application;

import java.time.DayOfWeek;
import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import dev.myatlas.capacity.domain.CommitmentRecurrence;

/** {@code POST /capacity/commitments}. */
@Schema(name = "CapacityCommitmentCreateRequest")
public record CommitmentCreateRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 200) @NotBlank @Size(max = 200) String title,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull CommitmentRecurrence recurrence,
		@Schema(nullable = true, description = "WEEKLY only: the weekday it takes place on") DayOfWeek dayOfWeek,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "Minutes per week; at most 1440 with dayOfWeek or for ONE_TIME") @NotNull @Min(1)
		@Max(CommitmentService.MAX_WEEK_MINUTES) Integer minutes,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "First day (WEEKLY) or the date (ONE_TIME)") @NotNull LocalDate effectiveFrom,
		@Schema(nullable = true, description = "WEEKLY only: last day, open-ended if null") LocalDate effectiveTo,
		@Schema(nullable = true, maxLength = 2000) @Size(max = 2000) String notes) {
}
