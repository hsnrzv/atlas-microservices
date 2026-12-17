package dev.myatlas.finance.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.myatlas.finance.ExpenseCategory;
import dev.myatlas.finance.ImpactCategory;
import dev.myatlas.finance.IncomeKind;
import dev.myatlas.finance.SavingCategory;
import dev.myatlas.finance.domain.GoalImpact.Values;
import dev.myatlas.finance.domain.ScheduleItem;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.ErrorCode;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.money.CurrencyCode;
import dev.myatlas.shared.money.Frequency;
import dev.myatlas.shared.money.MoneyJson;

/** The rules a goal impact satisfies as a whole (API-CONTRACT §9.8, PLAN-DATABASE §6.3). */
final class GoalImpactRules {

	static final int MAX_SCHEDULE_ITEMS = 120;

	static final String ACCOUNT_CATEGORY = "The baseline category a realised impact uses: an IncomeKind for INCOME, "
			+ "an ExpenseCategory for EXPENSE and DEBT_SERVICE, a SavingCategory for SAVINGS and ASSET; "
			+ "null otherwise (OTHER when omitted)";

	private GoalImpactRules() {
	}

	/** Amount checks of the entered money values (sign, scale per currency, range). */
	static List<FieldViolation> inputViolations(MoneyJson money, MoneyRangeJson confidence,
			List<ScheduleItemJson> schedule) {
		List<FieldViolation> errors = new ArrayList<>();
		if (money != null) {
			errors.addAll(money.inputViolations("money"));
		}
		if (confidence != null) {
			errors.addAll(confidence.low().inputViolations("confidence.low"));
			errors.addAll(confidence.high().inputViolations("confidence.high"));
		}
		if (schedule != null) {
			for (int i = 0; i < schedule.size(); i++) {
				errors.addAll(schedule.get(i).money().inputViolations("schedule[" + i + "].money"));
			}
		}
		return errors;
	}

	/** {@code 400} for invalid combinations, then {@code 422 CURRENCY_MISMATCH} for foreign currencies. */
	static void check(Values values) {
		List<FieldViolation> errors = new ArrayList<>();
		CurrencyCode currency = values.money().currency();
		boolean foreignCurrency = (values.low() != null && !values.low().currency().equals(currency))
				|| (values.high() != null && !values.high().currency().equals(currency))
				|| values.schedule().stream().anyMatch(item -> !item.getMoney().currency().equals(currency));
		checkFrequency(values, errors);
		checkSchedule(values, !foreignCurrency, errors);
		if (!foreignCurrency && values.low() != null && (values.low().amount().compareTo(values.money().amount()) > 0
				|| values.money().amount().compareTo(values.high().amount()) > 0)) {
			errors.add(FieldViolation.of("confidence", "Range", "must satisfy low <= money <= high"));
		}
		LocalDate to = values.effectiveTo() == null ? null : values.effectiveTo().date();
		if (to != null && to.isBefore(values.effectiveFrom().date())) {
			errors.add(FieldViolation.of("effectiveTo", "Period", "must not be before effectiveFrom"));
		}
		checkAccountCategory(values.category(), values.accountCategory(), errors);
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
		if (foreignCurrency) {
			throw AtlasException.of(ErrorCode.CURRENCY_MISMATCH,
					"The confidence range and schedule must use the impact's currency " + currency + ".");
		}
	}

	private static void checkFrequency(Values values, List<FieldViolation> errors) {
		Frequency frequency = values.frequency();
		switch (values.category()) {
			case ONE_TIME_COST -> {
				if (frequency != Frequency.ONE_TIME && frequency != Frequency.CUSTOM) {
					errors.add(FieldViolation.of("frequency", "Frequency",
							"must be ONE_TIME or CUSTOM for a ONE_TIME_COST"));
				}
			}
			case ASSET, LIABILITY -> {
				if (frequency != Frequency.ONE_TIME) {
					errors.add(FieldViolation.of("frequency", "Frequency",
							"must be ONE_TIME for an " + values.category() + " (a value, not a cash flow)"));
				}
			}
			default -> {
			}
		}
	}

	private static void checkSchedule(Values values, boolean sameCurrency, List<FieldViolation> errors) {
		List<ScheduleItem> schedule = values.schedule();
		if (values.frequency() != Frequency.CUSTOM) {
			if (!schedule.isEmpty()) {
				errors.add(FieldViolation.of("schedule", "Null", "is only allowed with frequency CUSTOM"));
			}
			return;
		}
		if (schedule.isEmpty()) {
			errors.add(FieldViolation.of("schedule", "Size",
					"must have 1 to " + MAX_SCHEDULE_ITEMS + " items for frequency CUSTOM"));
			return;
		}
		LocalDate from = values.effectiveFrom().earliestDay();
		LocalDate to = values.effectiveTo() == null ? null : values.effectiveTo().latestDay();
		Set<LocalDate> dates = new HashSet<>();
		BigDecimal sum = BigDecimal.ZERO;
		for (int i = 0; i < schedule.size(); i++) {
			ScheduleItem item = schedule.get(i);
			String field = "schedule[" + i + "].date";
			if (!dates.add(item.getDueDate())) {
				errors.add(FieldViolation.of(field, "Duplicate", "is listed more than once"));
			}
			if (item.getDueDate().isBefore(from) || (to != null && item.getDueDate().isAfter(to))) {
				errors.add(FieldViolation.of(field, "Period", "must be within effectiveFrom and effectiveTo"));
			}
			if (item.getMoney().amount().signum() == 0) {
				errors.add(FieldViolation.of("schedule[" + i + "].money.amount", "Positive", "must be positive"));
			}
			sum = sum.add(item.getMoney().amount());
		}
		if (sameCurrency && sum.compareTo(values.money().amount()) != 0) {
			errors.add(FieldViolation.of("schedule", "Sum", "must add up to money"));
		}
	}

	private static void checkAccountCategory(ImpactCategory category, String value, List<FieldViolation> errors) {
		Enum<?>[] allowed = switch (category) {
			case INCOME -> IncomeKind.values();
			case EXPENSE, DEBT_SERVICE -> ExpenseCategory.values();
			case SAVINGS, ASSET -> SavingCategory.values();
			case LIABILITY, ONE_TIME_COST -> null;
		};
		if (value == null) {
			return;
		}
		if (allowed == null) {
			errors.add(FieldViolation.of("accountCategory", "Null", "must be null for " + category));
		}
		else if (Arrays.stream(allowed).noneMatch(e -> e.name().equals(value))) {
			errors.add(FieldViolation.of("accountCategory", "InvalidEnum", "is not a category for " + category));
		}
	}

}
