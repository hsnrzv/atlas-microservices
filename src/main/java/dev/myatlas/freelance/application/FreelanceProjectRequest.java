package dev.myatlas.freelance.application;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import dev.myatlas.freelance.domain.FreelanceProjectStage;
import dev.myatlas.shared.money.MoneyJson;

/**
 * {@code POST /freelance/projects} and {@code PUT /freelance/projects/{freelanceProjectId}} (full replacement; blank
 * texts are stored as {@code null}).
 */
@Schema(name = "FreelanceProjectRequest")
public record FreelanceProjectRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 160, example = "Shop relaunch") @NotBlank @Size(
				max = 160) String name,
		@Schema(nullable = true, maxLength = 160, description = "Free-text client label; no client data is kept",
				example = "Bakery Müller") @Size(max = 160) String clientLabel,
		@Schema(nullable = true, maxLength = 120, example = "web app") @Size(max = 120) String kind,
		@Schema(nullable = true, description = "Default LEAD") FreelanceProjectStage stage,
		@Schema(nullable = true,
				description = "Required for COMPLETED and LOST, otherwise null; not in the future") LocalDate closedOn,
		@Schema(nullable = true,
				description = "Estimated value as entered; information only, never part of income totals or finance") @Valid MoneyJson estimatedValue,
		@Schema(nullable = true) LocalDate expectedStart,
		@Schema(nullable = true, description = "Not before expectedStart") LocalDate expectedEnd,
		@Schema(nullable = true, description = "The goal the project belongs to") UUID goalId,
		@Schema(nullable = true, description = "A node of goalId, e.g. the project milestone") UUID nodeId,
		@Schema(nullable = true, maxLength = 4000) @Size(max = 4000) String notes,
		@Schema(nullable = true,
				description = "The finance INCOME goal impacts the project earns (full replacement; null means none); "
						+ "an impact belongs to at most one project") @Size(max = 50) List<UUID> incomeImpactIds) {
}
