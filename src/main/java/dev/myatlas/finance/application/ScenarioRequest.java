package dev.myatlas.finance.application;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code POST /finance/scenarios} and {@code PUT /finance/scenarios/{scenarioId}} (full replacement). */
@Schema(name = "ScenarioRequest")
public record ScenarioRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 200, example = "Move to Munich") @NotBlank @Size(
				max = 200) String name,
		@Schema(nullable = true, maxLength = 4000) @Size(max = 4000) String assumptionNotes,
		@Schema(nullable = true, description = "The selected goal impacts (default none)") @Size(
				max = ScenarioRequest.MAX_IMPACTS) List<@NotNull UUID> impactIds) {

	public static final int MAX_IMPACTS = 200;

}
