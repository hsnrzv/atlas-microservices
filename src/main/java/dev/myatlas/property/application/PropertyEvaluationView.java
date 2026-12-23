package dev.myatlas.property.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.property.application.PropertyCandidateView.PropertyFinancingOptionView;
import dev.myatlas.property.domain.FinancingOption;
import dev.myatlas.property.domain.PropertyCandidate;

/** {@code GET /property/candidates/{propertyCandidateId}/evaluation}: see {@link PropertyEvaluator}. */
@Schema(name = "PropertyEvaluation",
		description = "A transparent evaluation of the owner's own assumptions; not advice, no tax. All money is in "
				+ "currency, rounded half-even to 2 places; a value is null when an input in missingInputs blocks it.")
public record PropertyEvaluationView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID candidateId,
		@Schema(requiredMode = RequiredMode.REQUIRED) String currency,
		@Schema(requiredMode = RequiredMode.REQUIRED) PropertyEvaluationInputs inputs,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "purchasePrice + one-time costs") BigDecimal acquisitionCost,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "acquisitionCost - principal (0 without a financing option)") BigDecimal equity,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "Annuity P*r/(1-(1+r)^-n) with r = annual/12/100, P/n when r = 0; interest only P*r; "
						+ "0 without a financing option") BigDecimal monthlyPayment,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "Monthly costs + yearly costs / 12") BigDecimal monthlyOperatingCost,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "expectedMonthlyRent * (1 - vacancyPercent/100)") BigDecimal effectiveMonthlyRent,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "effectiveMonthlyRent - monthlyOperatingCost - monthlyPayment, before tax") BigDecimal monthlyCashFlowBeforeTax,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "expectedMonthlyRent * 12 / purchasePrice * 100") BigDecimal grossYieldPercent,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "(effectiveMonthlyRent - monthlyOperatingCost) * 12 / acquisitionCost * 100") BigDecimal netYieldBeforeFinancingPercent,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "The date of the owner's assumptions") LocalDate estimateDate,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "Inputs that are missing (or a purchasePrice of 0) and block a value: purchasePrice, "
						+ "expectedMonthlyRent, vacancyPercent") List<String> missingInputs,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "1") String calculationVersion,
		@Schema(requiredMode = RequiredMode.REQUIRED) String disclaimer) {

	public static final String DISCLAIMER = "Calculated only from your own assumptions as of the estimate date. "
			+ "This is not financial, tax or legal advice: it contains no valuation, market data, taxes, "
			+ "depreciation or transaction risks, and all figures are before tax.";

	/** The inputs the evaluation used, as entered (amounts in currency). */
	@Schema(name = "PropertyEvaluationInputs")
	public record PropertyEvaluationInputs(
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) BigDecimal purchasePrice,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) BigDecimal expectedMonthlyRent,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) BigDecimal vacancyPercent,
			@Schema(requiredMode = RequiredMode.REQUIRED,
					description = "Sum of the ONE_TIME cost items") BigDecimal oneTimeCosts,
			@Schema(requiredMode = RequiredMode.REQUIRED,
					description = "Sum of the MONTHLY cost items") BigDecimal monthlyCosts,
			@Schema(requiredMode = RequiredMode.REQUIRED,
					description = "Sum of the YEARLY cost items") BigDecimal yearlyCosts,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
					description = "The option used; null for a purchase without financing") PropertyFinancingOptionView financingOption) {
	}

	static PropertyEvaluationView of(PropertyCandidate candidate, FinancingOption option,
			PropertyEvaluator.Result result) {
		String currency = candidate.getCurrency();
		PropertyEvaluationInputs inputs = new PropertyEvaluationInputs(
				Decimals.display(candidate.getPurchasePrice(), currency),
				Decimals.display(candidate.getExpectedMonthlyRent(), currency), candidate.getVacancyPercent(),
				Decimals.display(result.oneTimeCosts(), currency), Decimals.display(result.monthlyCosts(), currency),
				Decimals.display(result.yearlyCosts(), currency),
				option == null ? null : PropertyFinancingOptionView.of(option, currency));
		return new PropertyEvaluationView(candidate.getId(), currency, inputs, result.acquisitionCost(),
				result.equity(), result.monthlyPayment(), result.monthlyOperatingCost(), result.effectiveMonthlyRent(),
				result.monthlyCashFlowBeforeTax(), result.grossYieldPercent(), result.netYieldBeforeFinancingPercent(),
				candidate.getEstimateDate(), result.missingInputs(), PropertyEvaluator.CALCULATION_VERSION,
				DISCLAIMER);
	}

}
