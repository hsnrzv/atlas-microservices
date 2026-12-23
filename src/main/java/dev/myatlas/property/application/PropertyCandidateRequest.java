package dev.myatlas.property.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import dev.myatlas.property.domain.CostItemKind;
import dev.myatlas.property.domain.PropertyCandidateStage;
import dev.myatlas.property.domain.RepaymentType;
import dev.myatlas.shared.validation.IsoCurrency;

/**
 * {@code POST /property/candidates} and {@code PUT /property/candidates/{propertyCandidateId}} (full replacement).
 * Every amount is a decimal string in {@code currency}; all values are the owner's own assumptions. Cost items and
 * financing options are replaced as a whole: an entry with an {@code id} updates that entry, one without is added
 * and entries left out are removed.
 */
@Schema(name = "PropertyCandidateRequest")
public record PropertyCandidateRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 160,
				example = "Two-room flat near the park") @NotBlank @Size(max = 160) String title,
		@Schema(nullable = true, maxLength = 200, example = "Leipzig, Gohlis") @Size(max = 200) String locationLabel,
		@Schema(nullable = true, maxLength = 2000, pattern = PropertyCandidateRequest.URL_PATTERN,
				description = "A listing link the owner entered (http or https); never fetched") @Size(
						max = 2000) @Pattern(regexp = PropertyCandidateRequest.URL_PATTERN) String listingUrl,
		@Schema(nullable = true, description = "Default IDEA") PropertyCandidateStage stage,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "EUR", pattern = "^[A-Z]{3}$",
				description = "ISO 4217 code of every amount of the candidate") @NotNull @IsoCurrency String currency,
		@Schema(nullable = true, example = "240000.00",
				description = "In currency, at most its minor-unit decimals") @DecimalMin("0") BigDecimal purchasePrice,
		@Schema(nullable = true, example = "62.50") @DecimalMin(value = "0",
				inclusive = false) @Digits(integer = 7, fraction = 2) BigDecimal livingAreaSqm,
		@Schema(nullable = true, example = "850.00",
				description = "Cold rent the owner expects per month, in currency") @DecimalMin("0") BigDecimal expectedMonthlyRent,
		@Schema(nullable = true, example = "4.00",
				description = "Share of the year without rent, 0-100") @DecimalMin("0") @DecimalMax("100") @Digits(
						integer = 3, fraction = 2) BigDecimal vacancyPercent,
		@Schema(nullable = true, description = "The date of these assumptions") LocalDate estimateDate,
		@Schema(nullable = true) UUID goalId,
		@Schema(nullable = true, description = "A node of goalId, e.g. the purchase milestone") UUID nodeId,
		@Schema(nullable = true, maxLength = 4000) @Size(max = 4000) String notes,
		@Schema(nullable = true, description = "One-time and running costs (default none, at most 50)") List<@Valid @NotNull PropertyCostItemInput> costItems,
		@Schema(nullable = true,
				description = "Loans to compare (default none, at most 10, at most one selected)") List<@Valid @NotNull PropertyFinancingOptionInput> financingOptions) {

	public static final int MAX_COST_ITEMS = 50;

	public static final int MAX_FINANCING_OPTIONS = 10;

	static final String URL_PATTERN = "^https?://\\S+$";

	/** A cost item in the candidate's currency. */
	@Schema(name = "PropertyCostItemInput")
	public record PropertyCostItemInput(@Schema(nullable = true, description = "Omit to add a new item") UUID id,
			@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 120,
					example = "Real estate transfer tax") @NotBlank @Size(max = 120) String label,
			@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull CostItemKind kind,
			@Schema(requiredMode = RequiredMode.REQUIRED, example = "13200.00",
					description = "In the candidate's currency") @NotNull @DecimalMin("0") BigDecimal amount) {
	}

	/** A loan option in the candidate's currency. */
	@Schema(name = "PropertyFinancingOptionInput")
	public record PropertyFinancingOptionInput(
			@Schema(nullable = true, description = "Omit to add a new option") UUID id,
			@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 120,
					example = "Bank A, 15 years fixed") @NotBlank @Size(max = 120) String label,
			@Schema(requiredMode = RequiredMode.REQUIRED, example = "190000.00",
					description = "In the candidate's currency") @NotNull @DecimalMin(value = "0",
							inclusive = false) BigDecimal principal,
			@Schema(requiredMode = RequiredMode.REQUIRED, example = "3.650",
					description = "Nominal annual rate in percent, 0-30") @NotNull @DecimalMin("0") @DecimalMax("30") @Digits(
							integer = 2, fraction = 3) BigDecimal annualInterestPercent,
			@Schema(requiredMode = RequiredMode.REQUIRED, example = "360", minimum = "1",
					maximum = "600") @NotNull @Min(1) @Max(600) Integer termMonths,
			@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull RepaymentType repayment,
			@Schema(nullable = true, description = "The option the evaluation uses by default (default false)") Boolean selected) {
	}

}
