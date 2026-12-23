package dev.myatlas.freelance.application;

import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import dev.myatlas.shared.money.MoneyJson;

/** {@code PUT /freelance/profile} (full replacement; blank texts are stored as {@code null}). */
@Schema(name = "FreelanceProfileRequest")
public record FreelanceProfileRequest(
		@Schema(nullable = true,
				description = "Target monthly side income as entered; current and expected income live in finance") @Valid MoneyJson targetMonthlyIncome,
		@Schema(nullable = true, description = "When the target income should be reached") LocalDate targetDate,
		@Schema(nullable = true, minimum = "1", maximum = "100") @Min(1) @Max(100) Integer desiredProjectCount,
		@Schema(nullable = true, maxLength = 500, example = "Web apps, architecture consulting") @Size(
				max = 500) String desiredProjectTypes,
		@Schema(nullable = true, description = "The goal that plans the side business") UUID goalId,
		@Schema(nullable = true, description = "A node of goalId") UUID nodeId,
		@Schema(nullable = true, maxLength = 4000) @Size(max = 4000) String notes) {
}
