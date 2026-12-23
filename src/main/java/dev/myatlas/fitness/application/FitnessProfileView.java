package dev.myatlas.fitness.application;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.fitness.domain.FitnessProfile;

/** The owner's fitness profile; all fields {@code null} and version 0 before the first write. */
@Schema(name = "FitnessProfile")
public record FitnessProfileView(
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Integer currentSessionsPerWeek,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Integer targetSessionsPerWeek,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Integer selfAssessedStrength,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String restDays,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID nodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String notes,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static final FitnessProfileView EMPTY = of(FitnessProfile.Values.EMPTY, 0);

	static FitnessProfileView of(FitnessProfile profile) {
		return of(profile.values(), profile.getVersion());
	}

	private static FitnessProfileView of(FitnessProfile.Values values, long version) {
		return new FitnessProfileView(values.currentSessionsPerWeek(), values.targetSessionsPerWeek(),
				values.selfAssessedStrength(), values.restDays(), values.link().goalId(), values.link().nodeId(),
				values.notes(), version);
	}

}
