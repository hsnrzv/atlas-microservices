package dev.myatlas.career.application;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code POST /career/skills/{skillId}/assessments}: a dated self-assessment. */
@Schema(name = "SkillAssessmentRequest")
public record SkillAssessmentRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, minimum = "1", maximum = "5") @NotNull @Min(1) @Max(5) Integer level,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "2026-03-01") @NotNull LocalDate assessedOn,
		@Schema(nullable = true, maxLength = 2000) @Size(max = 2000) String notes) {
}
