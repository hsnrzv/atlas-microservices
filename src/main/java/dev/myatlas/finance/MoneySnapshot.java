package dev.myatlas.finance;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.shared.money.MoneyJson;

/**
 * One month of money per currency for the dashboard (project-instruction §5 item 6): actual income, expenses and
 * savings from the baseline, committed goal impacts, and planned impacts labelled separately. Currencies are never
 * converted or added.
 */
@Schema(name = "MoneySnapshot")
public record MoneySnapshot(@Schema(requiredMode = RequiredMode.REQUIRED, example = "2027-01") String month,
		@Schema(requiredMode = RequiredMode.REQUIRED) long baselineVersion,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<CurrencyMonth> currencies) {

	/** The month's projection figures in one currency, with the planned impacts that are not part of them. */
	@Schema(name = "MoneySnapshotCurrency")
	public record CurrencyMonth(@Schema(requiredMode = RequiredMode.REQUIRED, example = "EUR") String currency,
			@Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson income,
			@Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson expenses,
			@Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson savings,
			@Schema(requiredMode = RequiredMode.REQUIRED, description = "Committed impacts") MoneyJson goalIncome,
			@Schema(requiredMode = RequiredMode.REQUIRED, description = "Committed impacts") MoneyJson goalCosts,
			@Schema(requiredMode = RequiredMode.REQUIRED,
					description = "income − expenses − goalCosts + goalIncome") MoneyJson net,
			@Schema(requiredMode = RequiredMode.REQUIRED, description = "net − savings") MoneyJson netAfterSavings,
			@Schema(requiredMode = RequiredMode.REQUIRED) Planned planned) {
	}

	/** {@code PLANNED} and {@code SCENARIO} impacts in the month; not included in {@code net}. */
	@Schema(name = "MoneySnapshotPlanned")
	public record Planned(@Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson goalIncome,
			@Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson goalCosts,
			@Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson savings) {
	}

}
