package dev.myatlas.finance.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.finance.domain.Scenario;

/** A named selection of goal impacts with assumption notes (API-CONTRACT §9.8). */
@Schema(name = "Scenario")
public record ScenarioView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) String name, @Schema(nullable = true) String assumptionNotes,
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "Sorted; deleted impacts drop out") List<UUID> impactIds,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static ScenarioView of(Scenario scenario) {
		return new ScenarioView(scenario.getId(), scenario.getName(), scenario.getAssumptionNotes(),
				scenario.getImpactIds(), scenario.getCreatedAt(), scenario.getUpdatedAt(), scenario.getVersion());
	}

}
