package dev.myatlas.fitness.application;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import dev.myatlas.fitness.domain.FitnessCostFrequency;
import dev.myatlas.fitness.domain.FitnessProductKind;
import dev.myatlas.fitness.domain.FitnessProductStatus;
import dev.myatlas.shared.money.MoneyJson;

/** {@code POST /fitness/products} and {@code PUT /fitness/products/{productNoteId}} (full replacement). */
@Schema(name = "FitnessProductNoteRequest")
public record FitnessProductNoteRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 120, example = "Creatine") @NotBlank @Size(
				max = 120) String name,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull FitnessProductKind kind,
		@Schema(nullable = true, description = "Defaults to USING") FitnessProductStatus status,
		@Schema(nullable = true,
				description = "Cost as entered; information only, never part of finance projections") @Valid MoneyJson cost,
		@Schema(nullable = true, description = "Required with a cost, must be null without one")
		FitnessCostFrequency costFrequency,
		@Schema(nullable = true, maxLength = 2000) @Size(max = 2000) String note) {
}
