package dev.myatlas.finance.application;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import dev.myatlas.shared.money.MoneyJson;

/** An optional confidence range of an impact: {@code low ≤ money ≤ high}, in the impact's currency. */
@Schema(name = "MoneyRange")
public record MoneyRangeJson(@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid MoneyJson low,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid MoneyJson high) {
}
