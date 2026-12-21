package dev.myatlas.finance.application;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import dev.myatlas.finance.BaselineFrequency;
import dev.myatlas.finance.ExpenseCategory;
import dev.myatlas.finance.FinancialBaselineRequest;
import dev.myatlas.finance.ImpactCategory;
import dev.myatlas.finance.IncomeBasis;
import dev.myatlas.finance.IncomeKind;
import dev.myatlas.finance.SavingCategory;
import dev.myatlas.finance.SavingKind;
import dev.myatlas.finance.application.GoalImpactView.BaselineItemRef;
import dev.myatlas.finance.application.GoalImpactView.BaselineItemType;
import dev.myatlas.finance.domain.BaselineItem;
import dev.myatlas.finance.domain.Expense;
import dev.myatlas.finance.domain.FinanceBaseline;
import dev.myatlas.finance.domain.GoalImpact;
import dev.myatlas.finance.domain.IncomeSource;
import dev.myatlas.finance.domain.SavingPosition;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.ErrorCode;
import dev.myatlas.shared.money.Frequency;

/**
 * Turns a goal impact into its actual baseline item when it is realised (BE-6.03): links an existing item or appends
 * a new one derived from the impact, and sets {@code originImpactId} so the impact is never counted twice.
 */
final class RealizedItems {

	private RealizedItems() {
	}

	/** The baseline list an impact category realises into; empty for one-time costs and liabilities. */
	static Optional<BaselineItemType> typeOf(ImpactCategory category) {
		return switch (category) {
			case INCOME -> Optional.of(BaselineItemType.INCOME_SOURCE);
			case EXPENSE, DEBT_SERVICE -> Optional.of(BaselineItemType.EXPENSE);
			case SAVINGS, ASSET -> Optional.of(BaselineItemType.SAVING_POSITION);
			case ONE_TIME_COST, LIABILITY -> Optional.empty();
		};
	}

	/** Links the existing, unlinked item {@code itemId} of the matching list to the impact. */
	static BaselineItemRef link(FinanceBaseline baseline, GoalImpact impact, BaselineItemType type, UUID itemId) {
		BaselineItem item = items(baseline, type).stream()
			.filter(candidate -> candidate.getId().equals(itemId))
			.findFirst()
			.orElseThrow(() -> AtlasException.notFound("Baseline item"));
		if (item.getOriginImpactId() != null) {
			throw AtlasException.rule("The baseline item already realises another goal impact.");
		}
		if (!item.getMoney().currency().equals(impact.getMoney().currency())) {
			throw AtlasException.of(ErrorCode.CURRENCY_MISMATCH, "The baseline item is in "
					+ item.getMoney().currency().value() + ", the impact in "
					+ impact.getMoney().currency().value() + ".");
		}
		item.realises(impact.getId());
		return new BaselineItemRef(type, item.getId());
	}

	/** Appends a new item derived from the impact (name, money, frequency and period). */
	static BaselineItemRef create(FinanceBaseline baseline, GoalImpact impact, BaselineItemType type) {
		if (impact.getFrequency() == Frequency.CUSTOM) {
			throw AtlasException.rule("A CUSTOM impact has no baseline frequency; "
					+ "realise it by linking an existing baseline item (baselineItemId).");
		}
		List<? extends BaselineItem> list = items(baseline, type);
		if (list.size() >= FinancialBaselineRequest.MAX_ITEMS) {
			throw AtlasException.rule("The baseline list is full (" + FinancialBaselineRequest.MAX_ITEMS + " items).");
		}
		UUID id = UUID.randomUUID();
		UUID owner = baseline.getOwnerId();
		int sortOrder = list.size();
		BaselineFrequency frequency = BaselineFrequency.of(impact.getFrequency());
		LocalDate from = impact.getEffectiveFrom().earliestDay();
		LocalDate to = impact.getEffectiveTo() == null ? null : impact.getEffectiveTo().latestDay();
		switch (type) {
			case INCOME_SOURCE -> {
				IncomeSource income = new IncomeSource(id, owner, impact.getId());
				income.update(sortOrder, impact.getTitle(),
						parse(IncomeKind.class, impact.getAccountCategory(), IncomeKind.OTHER), impact.getMoney(),
						frequency, IncomeBasis.UNKNOWN, from, to, impact.getNotes());
				baseline.incomeSources().add(income);
			}
			case EXPENSE -> {
				Expense expense = new Expense(id, owner, impact.getId());
				ExpenseCategory category = impact.getCategory() == ImpactCategory.DEBT_SERVICE
						? ExpenseCategory.DEBT_SERVICE
						: parse(ExpenseCategory.class, impact.getAccountCategory(), ExpenseCategory.OTHER);
				expense.update(sortOrder, category, impact.getTitle(), impact.getMoney(), frequency, from, to,
						impact.getNotes());
				baseline.expenses().add(expense);
			}
			case SAVING_POSITION -> {
				SavingPosition saving = new SavingPosition(id, owner, impact.getId());
				SavingCategory category = parse(SavingCategory.class, impact.getAccountCategory(),
						SavingCategory.OTHER);
				if (impact.getCategory() == ImpactCategory.ASSET) {
					saving.update(sortOrder, category, impact.getTitle(), SavingKind.BALANCE, impact.getMoney(), null,
							from, null, null, impact.getNotes());
				}
				else {
					saving.update(sortOrder, category, impact.getTitle(), SavingKind.CONTRIBUTION, impact.getMoney(),
							frequency, null, from, to, impact.getNotes());
				}
				baseline.savingPositions().add(saving);
			}
		}
		return new BaselineItemRef(type, id);
	}

	private static List<? extends BaselineItem> items(FinanceBaseline baseline, BaselineItemType type) {
		return switch (type) {
			case INCOME_SOURCE -> baseline.incomeSources();
			case EXPENSE -> baseline.expenses();
			case SAVING_POSITION -> baseline.savingPositions();
		};
	}

	private static <E extends Enum<E>> E parse(Class<E> type, String value, E fallback) {
		return Arrays.stream(type.getEnumConstants())
			.filter(constant -> constant.name().equals(value))
			.findFirst()
			.orElse(fallback);
	}

}
