package dev.myatlas.finance;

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

import dev.myatlas.shared.money.MoneyJson;

/**
 * {@code PUT /finance/baseline} and the onboarding {@code financial-baseline} payload (API-CONTRACT §9.8, §9.3): the
 * complete actual baseline. An item with an {@code id} updates that item, one without is added, and items left out
 * are removed.
 */
@Schema(name = "FinancialBaselineRequest")
public record FinancialBaselineRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(
				max = MAX_ITEMS) List<@Valid @NotNull IncomeSourceInput> incomeSources,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(
				max = MAX_ITEMS) List<@Valid @NotNull ExpenseInput> expenses,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(
				max = MAX_ITEMS) List<@Valid @NotNull SavingPositionInput> savingPositions) {

	/** Most items per list. */
	public static final int MAX_ITEMS = 100;

	public static final FinancialBaselineRequest EMPTY = new FinancialBaselineRequest(List.of(), List.of(), List.of());

	/** An income source; {@code basis} is required because it is never assumed (§12.4). */
	@Schema(name = "IncomeSourceInput")
	public record IncomeSourceInput(@Schema(nullable = true, description = "Omit to add a new item") UUID id,
			@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 200, example = "Salary") @NotBlank @Size(
					max = 200) String name,
			@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull IncomeKind kind,
			@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid MoneyJson money,
			@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull BaselineFrequency frequency,
			@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull IncomeBasis basis,
			@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull LocalDate effectiveFrom,
			@Schema(nullable = true) LocalDate effectiveTo,
			@Schema(nullable = true, maxLength = 2000) @Size(max = 2000) String notes) {
	}

	/** A recurring expense; several may share a category (e.g. insurance policies), {@code name} tells them apart. */
	@Schema(name = "ExpenseInput")
	public record ExpenseInput(@Schema(nullable = true, description = "Omit to add a new item") UUID id,
			@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull ExpenseCategory category,
			@Schema(nullable = true, maxLength = 200, example = "Liability insurance") @Size(max = 200) @Pattern(
					regexp = "(?s).*\\S.*") String name,
			@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid MoneyJson money,
			@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull BaselineFrequency frequency,
			@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull LocalDate effectiveFrom,
			@Schema(nullable = true) LocalDate effectiveTo,
			@Schema(nullable = true, maxLength = 2000) @Size(max = 2000) String notes) {
	}

	/**
	 * A saving or investment position: a {@code BALANCE} needs {@code valuationDate} (and no frequency or period); a
	 * {@code CONTRIBUTION} needs {@code frequency} and {@code effectiveFrom} (and no valuation date).
	 */
	@Schema(name = "SavingPositionInput")
	public record SavingPositionInput(@Schema(nullable = true, description = "Omit to add a new item") UUID id,
			@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull SavingCategory category,
			@Schema(nullable = true, maxLength = 200, example = "World ETF") @Size(max = 200) @Pattern(
					regexp = "(?s).*\\S.*") String name,
			@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull SavingKind kind,
			@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid MoneyJson money,
			@Schema(nullable = true, description = "CONTRIBUTION only") BaselineFrequency frequency,
			@Schema(nullable = true, description = "BALANCE only") LocalDate valuationDate,
			@Schema(nullable = true, description = "CONTRIBUTION only") LocalDate effectiveFrom,
			@Schema(nullable = true, description = "CONTRIBUTION only") LocalDate effectiveTo,
			@Schema(nullable = true, maxLength = 2000) @Size(max = 2000) String notes) {
	}

}
