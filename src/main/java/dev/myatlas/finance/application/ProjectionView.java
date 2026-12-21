package dev.myatlas.finance.application;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.finance.ImpactState;
import dev.myatlas.shared.money.Frequency;
import dev.myatlas.shared.money.MoneyJson;

/**
 * {@code GET /finance/projections} (§7.3): a deterministic monthly cash-flow projection per currency, with every
 * input, its monthly amounts or the reason it is excluded, and the assumptions. Not a tax calculation, investment
 * advice or a guaranteed forecast.
 */
@Schema(name = "Projection")
public record ProjectionView(
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "2027-01", pattern = "^\\d{4}-\\d{2}$") String from,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "12") int months,
		@Schema(nullable = true, description = "null: baseline and COMMITTED impacts only") ScenarioRef scenario,
		@Schema(requiredMode = RequiredMode.REQUIRED) long baselineVersion,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "1") String calculationVersion,
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "Sorted by currency; never converted") List<CurrencyProjection> currencies,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<ProjectionInput> inputs,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<String> assumptions) {

	/** The scenario the projection used, with the version at calculation time. */
	@Schema(name = "ProjectionScenario")
	public record ScenarioRef(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
			@Schema(requiredMode = RequiredMode.REQUIRED) String name, @Schema(nullable = true) String assumptionNotes,
			@Schema(requiredMode = RequiredMode.REQUIRED) long version) {
	}

	/** One currency's months and totals. */
	@Schema(name = "CurrencyProjection")
	public record CurrencyProjection(@Schema(requiredMode = RequiredMode.REQUIRED, example = "EUR") String currency,
			@Schema(requiredMode = RequiredMode.REQUIRED) List<ProjectionMonth> months,
			@Schema(requiredMode = RequiredMode.REQUIRED) ProjectionFigures totals) {
	}

	/** The figures of one month. */
	@Schema(name = "ProjectionMonth")
	public record ProjectionMonth(
			@Schema(requiredMode = RequiredMode.REQUIRED, example = "2027-01", pattern = "^\\d{4}-\\d{2}$") String month,
			@Schema(requiredMode = RequiredMode.REQUIRED) ProjectionFigures figures) {
	}

	/** {@code net = income - expenses - goalCosts + goalIncome}; {@code netAfterSavings = net - savings}. */
	@Schema(name = "ProjectionFigures")
	public record ProjectionFigures(@Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson income,
			@Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson expenses,
			@Schema(requiredMode = RequiredMode.REQUIRED, description = "Baseline contributions and SAVINGS impacts") MoneyJson savings,
			@Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson goalIncome,
			@Schema(requiredMode = RequiredMode.REQUIRED, description = "EXPENSE, DEBT_SERVICE and ONE_TIME_COST impacts") MoneyJson goalCosts,
			@Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson net,
			@Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson netAfterSavings) {
	}

	/** An input with its monthly amounts, or the reason it does not count. */
	@Schema(name = "ProjectionInput")
	public record ProjectionInput(@Schema(requiredMode = RequiredMode.REQUIRED) ProjectionInputType type,
			@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
			@Schema(nullable = true, description = "Item name or impact title") String name,
			@Schema(requiredMode = RequiredMode.REQUIRED, description = "The item's or impact's category or kind") String category,
			@Schema(nullable = true, description = "Goal impacts only") UUID goalId,
			@Schema(nullable = true, description = "Goal impacts only") ImpactState state,
			@Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson money,
			@Schema(nullable = true, description = "null for saving balances") Frequency frequency,
			@Schema(nullable = true) LocalDate effectiveFrom, @Schema(nullable = true) LocalDate effectiveTo,
			@Schema(requiredMode = RequiredMode.REQUIRED, description = "Impact version, or the baseline version for baseline items") long version,
			@Schema(nullable = true, description = "The line it counts in; null when excluded") ProjectionLine line,
			@Schema(nullable = true) ExclusionReason excludedReason,
			@Schema(requiredMode = RequiredMode.REQUIRED, description = "Months with an amount") List<MonthAmount> amounts) {
	}

	/** An input's amount in a month. */
	@Schema(name = "ProjectionMonthAmount")
	public record MonthAmount(
			@Schema(requiredMode = RequiredMode.REQUIRED, example = "2027-01", pattern = "^\\d{4}-\\d{2}$") String month,
			@Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson money) {
	}

	/** Where an input comes from. */
	public enum ProjectionInputType {
		INCOME_SOURCE, EXPENSE, SAVING_POSITION, GOAL_IMPACT
	}

	/** The figure an input adds to. */
	public enum ProjectionLine {
		INCOME, EXPENSES, SAVINGS, GOAL_INCOME, GOAL_COSTS
	}

	/** Why an input does not count. */
	public enum ExclusionReason {
		/** Realised: counted through its baseline item. */
		REALIZED,
		/** PLANNED or SCENARIO impact and no scenario selected. */
		NOT_COMMITTED,
		/** PLANNED or SCENARIO impact the selected scenario does not include. */
		NOT_IN_SCENARIO,
		/** Asset, liability or saving balance: a stock value, not a cash flow. */
		NOT_CASH_FLOW,
		/** No occurrence within the projected months. */
		OUTSIDE_PERIOD
	}

}
