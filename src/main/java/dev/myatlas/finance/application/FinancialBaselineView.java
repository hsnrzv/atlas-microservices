package dev.myatlas.finance.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.finance.BaselineFrequency;
import dev.myatlas.finance.ExpenseCategory;
import dev.myatlas.finance.IncomeBasis;
import dev.myatlas.finance.IncomeKind;
import dev.myatlas.finance.SavingCategory;
import dev.myatlas.finance.SavingKind;
import dev.myatlas.finance.domain.BaselineItem;
import dev.myatlas.finance.domain.Expense;
import dev.myatlas.finance.domain.FinanceBaseline;
import dev.myatlas.finance.domain.IncomeSource;
import dev.myatlas.finance.domain.SavingPosition;
import dev.myatlas.shared.money.MoneyJson;

/**
 * {@code GET /finance/baseline} (API-CONTRACT §9.8): the actual baseline. {@code originImpactId} names the goal
 * impact an item realises (read-only). {@code version} is {@code 0} and the lists are empty before the first write.
 */
@Schema(name = "FinancialBaseline")
public record FinancialBaselineView(
		@Schema(requiredMode = RequiredMode.REQUIRED) List<IncomeSourceView> incomeSources,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<ExpenseView> expenses,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<SavingPositionView> savingPositions,
		@Schema(nullable = true) Instant updatedAt, @Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static final FinancialBaselineView EMPTY = new FinancialBaselineView(List.of(), List.of(), List.of(), null, 0);

	static FinancialBaselineView of(FinanceBaseline baseline) {
		return new FinancialBaselineView(ordered(baseline.incomeSources(), IncomeSourceView::of),
				ordered(baseline.expenses(), ExpenseView::of), ordered(baseline.savingPositions(), SavingPositionView::of),
				baseline.getUpdatedAt(), baseline.getVersion());
	}

	private static <T extends BaselineItem, V> List<V> ordered(List<T> items, Function<T, V> view) {
		return items.stream().sorted(Comparator.comparingInt(BaselineItem::getSortOrder)).map(view).toList();
	}

	@Schema(name = "IncomeSource")
	public record IncomeSourceView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
			@Schema(requiredMode = RequiredMode.REQUIRED) String name,
			@Schema(requiredMode = RequiredMode.REQUIRED) IncomeKind kind,
			@Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson money,
			@Schema(requiredMode = RequiredMode.REQUIRED) BaselineFrequency frequency,
			@Schema(requiredMode = RequiredMode.REQUIRED) IncomeBasis basis,
			@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate effectiveFrom,
			@Schema(nullable = true) LocalDate effectiveTo, @Schema(nullable = true) String notes,
			@Schema(nullable = true) UUID originImpactId) {

		static IncomeSourceView of(IncomeSource item) {
			return new IncomeSourceView(item.getId(), item.getName(), item.getKind(), MoneyJson.of(item.getMoney()),
					item.getFrequency(), item.getBasis(), item.getEffectiveFrom(), item.getEffectiveTo(),
					item.getNotes(), item.getOriginImpactId());
		}

	}

	@Schema(name = "Expense")
	public record ExpenseView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
			@Schema(requiredMode = RequiredMode.REQUIRED) ExpenseCategory category,
			@Schema(nullable = true) String name, @Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson money,
			@Schema(requiredMode = RequiredMode.REQUIRED) BaselineFrequency frequency,
			@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate effectiveFrom,
			@Schema(nullable = true) LocalDate effectiveTo, @Schema(nullable = true) String notes,
			@Schema(nullable = true) UUID originImpactId) {

		static ExpenseView of(Expense item) {
			return new ExpenseView(item.getId(), item.getCategory(), item.getName(), MoneyJson.of(item.getMoney()),
					item.getFrequency(), item.getEffectiveFrom(), item.getEffectiveTo(), item.getNotes(),
					item.getOriginImpactId());
		}

	}

	@Schema(name = "SavingPosition")
	public record SavingPositionView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
			@Schema(requiredMode = RequiredMode.REQUIRED) SavingCategory category,
			@Schema(nullable = true) String name, @Schema(requiredMode = RequiredMode.REQUIRED) SavingKind kind,
			@Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson money,
			@Schema(nullable = true) BaselineFrequency frequency, @Schema(nullable = true) LocalDate valuationDate,
			@Schema(nullable = true) LocalDate effectiveFrom, @Schema(nullable = true) LocalDate effectiveTo,
			@Schema(nullable = true) String notes, @Schema(nullable = true) UUID originImpactId) {

		static SavingPositionView of(SavingPosition item) {
			return new SavingPositionView(item.getId(), item.getCategory(), item.getName(), item.getKind(),
					MoneyJson.of(item.getMoney()), item.getFrequency(), item.getValuationDate(),
					item.getEffectiveFrom(), item.getEffectiveTo(), item.getNotes(), item.getOriginImpactId());
		}

	}

}
