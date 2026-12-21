package dev.myatlas.finance.application;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.finance.FinanceOnboarding;
import dev.myatlas.finance.FinancialBaselineRequest;
import dev.myatlas.finance.FinancialBaselineRequest.ExpenseInput;
import dev.myatlas.finance.FinancialBaselineRequest.IncomeSourceInput;
import dev.myatlas.finance.FinancialBaselineRequest.SavingPositionInput;
import dev.myatlas.finance.SavingKind;
import dev.myatlas.finance.domain.BaselineItem;
import dev.myatlas.finance.domain.Expense;
import dev.myatlas.finance.domain.FinanceBaseline;
import dev.myatlas.finance.domain.FinanceBaselineRepository;
import dev.myatlas.finance.domain.IncomeSource;
import dev.myatlas.finance.domain.SavingPosition;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.web.ETags;

/** The actual financial baseline (BE-6.01): read and replace as one versioned aggregate. */
@Service
@Transactional
public class BaselineService implements FinanceOnboarding {

	private final FinanceBaselineRepository baselines;

	private final JdbcClient jdbc;

	private final Clock clock;

	BaselineService(FinanceBaselineRepository baselines, JdbcClient jdbc, Clock clock) {
		this.baselines = baselines;
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public FinancialBaselineView get(OwnerId owner) {
		return baselines.findById(owner.value()).map(FinancialBaselineView::of).orElse(FinancialBaselineView.EMPTY);
	}

	/** {@code PUT /finance/baseline} ({@code If-Match} required; {@code "0"} before the first write). */
	public FinancialBaselineView replace(OwnerId owner, String ifMatch, FinancialBaselineRequest request) {
		FinanceBaseline baseline = load(owner);
		ETags.requireMatch(ifMatch, baseline.getVersion());
		return apply(baseline, request);
	}

	/** The onboarding step ({@code financial-baseline}): replaces the baseline without a version check. */
	@Override
	public void replaceBaseline(OwnerId owner, FinancialBaselineRequest request) {
		apply(load(owner), request);
	}

	/** The owner's baseline, created on first use. */
	FinanceBaseline load(OwnerId owner) {
		Timestamp now = Timestamp.from(clock.instant());
		jdbc.sql("""
				insert into finance_baseline (owner_id, created_at, updated_at, version)
				values (:owner, :now, :now, 0)
				on conflict (owner_id) do nothing""").param("owner", owner.value()).param("now", now).update();
		return baselines.findById(owner.value()).orElseThrow();
	}

	private FinancialBaselineView apply(FinanceBaseline baseline, FinancialBaselineRequest request) {
		validate(baseline, request);
		UUID owner = baseline.getOwnerId();
		replaceItems(baseline.incomeSources(), request.incomeSources(), IncomeSourceInput::id,
				() -> new IncomeSource(UUID.randomUUID(), owner, null),
				(item, input, order) -> item.update(order, input.name().strip(), input.kind(),
						input.money().toMoney(), input.frequency(), input.basis(), input.effectiveFrom(),
						input.effectiveTo(), blankToNull(input.notes())));
		replaceItems(baseline.expenses(), request.expenses(), ExpenseInput::id,
				() -> new Expense(UUID.randomUUID(), owner, null),
				(item, input, order) -> item.update(order, input.category(), blankToNull(input.name()),
						input.money().toMoney(), input.frequency(), input.effectiveFrom(), input.effectiveTo(),
						blankToNull(input.notes())));
		replaceItems(baseline.savingPositions(), request.savingPositions(), SavingPositionInput::id,
				() -> new SavingPosition(UUID.randomUUID(), owner, null),
				(item, input, order) -> item.update(order, input.category(), blankToNull(input.name()),
						input.kind(), input.money().toMoney(), input.frequency(), input.valuationDate(),
						input.effectiveFrom(), input.effectiveTo(), blankToNull(input.notes())));
		Instant now = clock.instant();
		baseline.touch(now);
		baselines.flush();
		return FinancialBaselineView.of(baseline);
	}

	private interface Updater<T, I> {

		void update(T item, I input, int sortOrder);

	}

	private static <T extends BaselineItem, I> void replaceItems(List<T> items, List<I> inputs,
			Function<I, UUID> idOf, Supplier<T> factory, Updater<T, I> updater) {
		Map<UUID, T> existing = new LinkedHashMap<>();
		items.forEach(item -> existing.put(item.getId(), item));
		Set<UUID> kept = new HashSet<>();
		List<T> added = new ArrayList<>();
		for (int i = 0; i < inputs.size(); i++) {
			I input = inputs.get(i);
			UUID id = idOf.apply(input);
			T item = id == null ? factory.get() : existing.get(id);
			updater.update(item, input, i);
			if (id == null) {
				added.add(item);
			}
			else {
				kept.add(id);
			}
		}
		items.removeIf(item -> !kept.contains(item.getId()));
		items.addAll(added);
	}

	private static void validate(FinanceBaseline baseline, FinancialBaselineRequest request) {
		List<FieldViolation> errors = new ArrayList<>();
		checkIds("incomeSources", request.incomeSources(), IncomeSourceInput::id,
				ids(baseline.incomeSources()), errors);
		checkIds("expenses", request.expenses(), ExpenseInput::id, ids(baseline.expenses()), errors);
		checkIds("savingPositions", request.savingPositions(), SavingPositionInput::id,
				ids(baseline.savingPositions()), errors);
		for (int i = 0; i < request.incomeSources().size(); i++) {
			IncomeSourceInput input = request.incomeSources().get(i);
			String path = "incomeSources[" + i + "]";
			errors.addAll(input.money().inputViolations(path + ".money"));
			checkPeriod(path, input.effectiveFrom(), input.effectiveTo(), errors);
		}
		for (int i = 0; i < request.expenses().size(); i++) {
			ExpenseInput input = request.expenses().get(i);
			String path = "expenses[" + i + "]";
			errors.addAll(input.money().inputViolations(path + ".money"));
			checkPeriod(path, input.effectiveFrom(), input.effectiveTo(), errors);
		}
		for (int i = 0; i < request.savingPositions().size(); i++) {
			SavingPositionInput input = request.savingPositions().get(i);
			String path = "savingPositions[" + i + "]";
			errors.addAll(input.money().inputViolations(path + ".money"));
			checkShape(path, input, errors);
		}
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
	}

	private static Set<UUID> ids(List<? extends BaselineItem> items) {
		Set<UUID> ids = new HashSet<>();
		items.forEach(item -> ids.add(item.getId()));
		return ids;
	}

	private static <I> void checkIds(String list, List<I> inputs, Function<I, UUID> idOf, Set<UUID> existing,
			List<FieldViolation> errors) {
		Set<UUID> seen = new HashSet<>();
		for (int i = 0; i < inputs.size(); i++) {
			UUID id = idOf.apply(inputs.get(i));
			if (id == null) {
				continue;
			}
			String field = list + "[" + i + "].id";
			if (!existing.contains(id)) {
				errors.add(FieldViolation.of(field, "Unknown", "is not an item of this list; omit it to add one"));
			}
			else if (!seen.add(id)) {
				errors.add(FieldViolation.of(field, "Duplicate", "is listed more than once"));
			}
		}
	}

	private static void checkPeriod(String path, LocalDate from, LocalDate to, List<FieldViolation> errors) {
		if (from != null && to != null && to.isBefore(from)) {
			errors.add(FieldViolation.of(path + ".effectiveTo", "Period", "must not be before effectiveFrom"));
		}
	}

	private static void checkShape(String path, SavingPositionInput input, List<FieldViolation> errors) {
		if (input.kind() == SavingKind.BALANCE) {
			if (input.valuationDate() == null) {
				errors.add(FieldViolation.of(path + ".valuationDate", "NotNull", "is required for a BALANCE"));
			}
			requireAbsent(path + ".frequency", input.frequency(), "BALANCE", errors);
			requireAbsent(path + ".effectiveFrom", input.effectiveFrom(), "BALANCE", errors);
			requireAbsent(path + ".effectiveTo", input.effectiveTo(), "BALANCE", errors);
		}
		else if (input.kind() == SavingKind.CONTRIBUTION) {
			if (input.frequency() == null) {
				errors.add(FieldViolation.of(path + ".frequency", "NotNull", "is required for a CONTRIBUTION"));
			}
			if (input.effectiveFrom() == null) {
				errors.add(FieldViolation.of(path + ".effectiveFrom", "NotNull", "is required for a CONTRIBUTION"));
			}
			requireAbsent(path + ".valuationDate", input.valuationDate(), "CONTRIBUTION", errors);
			checkPeriod(path, input.effectiveFrom(), input.effectiveTo(), errors);
		}
	}

	private static void requireAbsent(String field, Object value, String kind, List<FieldViolation> errors) {
		if (value != null) {
			errors.add(FieldViolation.of(field, "Null", "must be null for a " + kind));
		}
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

}
