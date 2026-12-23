package dev.myatlas.career.application;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.career.domain.CareerProfile;

/** The owner's career profile; all fields {@code null} and version 0 before the first write. */
@Schema(name = "CareerProfile")
public record CareerProfileView(@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String currentRole,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String targetRole,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String notes,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static final CareerProfileView EMPTY = new CareerProfileView(null, null, null, null, 0);

	static CareerProfileView of(CareerProfile profile) {
		return new CareerProfileView(profile.getCurrentRole(), profile.getTargetRole(), profile.getGoalId(),
				profile.getNotes(), profile.getVersion());
	}

}
