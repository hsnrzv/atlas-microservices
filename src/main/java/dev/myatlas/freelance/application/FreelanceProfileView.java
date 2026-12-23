package dev.myatlas.freelance.application;

import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.freelance.domain.FreelanceProfile;
import dev.myatlas.shared.money.MoneyJson;

/** The owner's freelance profile; all fields {@code null} and version 0 before the first write. */
@Schema(name = "FreelanceProfile")
public record FreelanceProfileView(
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) MoneyJson targetMonthlyIncome,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) LocalDate targetDate,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Integer desiredProjectCount,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String desiredProjectTypes,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID nodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String notes,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static final FreelanceProfileView EMPTY = new FreelanceProfileView(null, null, null, null, null, null, null, 0);

	static FreelanceProfileView of(FreelanceProfile profile) {
		return new FreelanceProfileView(MoneyJson.of(profile.getTargetMonthlyIncome()), profile.getTargetDate(),
				profile.getDesiredProjectCount(), profile.getDesiredProjectTypes(), profile.getGoalLink().goalId(),
				profile.getGoalLink().nodeId(), profile.getNotes(), profile.getVersion());
	}

}
