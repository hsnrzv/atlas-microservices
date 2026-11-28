package dev.myatlas.goals.application;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;

import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.shared.validation.Range;

/** A secondary Life Dimension of a goal; {@code weight} {@code 0 < w ≤ 1}, {@code null} counts as 1 (FQ-20). */
@Schema(name = "SecondaryArea")
public record SecondaryArea(@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull IkigaiAreaKey areaKey,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true, example = "0.3") @Range(min = "0",
				minInclusive = false, max = "1", maxScale = 3) BigDecimal weight) {
}
