package dev.myatlas.career.application;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import dev.myatlas.career.domain.LearningItemKind;
import dev.myatlas.career.domain.LearningItemStatus;
import dev.myatlas.shared.money.MoneyJson;
import dev.myatlas.shared.time.PlannedDate;

/** {@code POST /career/learning-items} and {@code PUT /career/learning-items/{itemId}} (full replacement). */
@Schema(name = "LearningItemRequest")
public record LearningItemRequest(@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull LearningItemKind kind,
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 200,
				example = "Designing Data-Intensive Applications") @NotBlank @Size(max = 200) String title,
		@Schema(nullable = true, maxLength = 200) @Size(max = 200) String provider,
		@Schema(nullable = true, maxLength = 2000, pattern = LearningItemRequest.URL_PATTERN,
				description = "A link the owner entered (http or https)") @Size(max = 2000) @Pattern(
						regexp = LearningItemRequest.URL_PATTERN) String url,
		@Schema(nullable = true, description = "Default PLANNED") LearningItemStatus status,
		@Schema(nullable = true) UUID goalId,
		@Schema(nullable = true, description = "A node of goalId, e.g. the learning milestone") UUID nodeId,
		@Schema(nullable = true) @Valid PlannedDate targetDate,
		@Schema(nullable = true, description = "Required when status is COMPLETED, otherwise null") LocalDate completedOn,
		@Schema(nullable = true,
				description = "Estimated cost as entered; information only, add a finance goal impact to plan it") @Valid MoneyJson cost,
		@Schema(nullable = true, maxLength = 2000) @Size(max = 2000) String prerequisites,
		@Schema(nullable = true, maxLength = 2000) @Size(max = 2000) String notes,
		@Schema(nullable = true, description = "The owner's skills the item builds (default none)") @Size(
				max = LearningItemRequest.MAX_SKILLS) List<@NotNull UUID> skillIds) {

	public static final int MAX_SKILLS = 50;

	static final String URL_PATTERN = "^https?://\\S+$";

}
