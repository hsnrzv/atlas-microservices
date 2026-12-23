package dev.myatlas.freelance.application;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code POST}/{@code PUT} of a time entry (full replacement; a blank note is stored as {@code null}). */
@Schema(name = "FreelanceTimeEntryRequest")
public record FreelanceTimeEntryRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "Not in the future") @NotNull LocalDate occurredOn,
		@Schema(requiredMode = RequiredMode.REQUIRED, minimum = "1", maximum = "1440",
				example = "90") @NotNull @Min(1) @Max(1440) Integer durationMinutes,
		@Schema(nullable = true, maxLength = 1000) @Size(max = 1000) String note) {
}
